# Passthrough: la identidad del usuario llega hasta el API server

Overlay **opcional** sobre el despliegue primary. Cambia los MCP servers a
`cluster_auth_mode = "passthrough"` y configura GKE para confiar en los tokens
OIDC de Keycloak. Entonces el API server autoriza **al usuario** (no a la
ServiceAccount).

## 1. Habilitar OIDC en el cluster (una vez)

**Requisito**: el control plane de GKE debe poder alcanzar el issuer. El Service
interno de Keycloak (`keycloak.keycloak.svc.cluster.local`) **no** es alcanzable
desde el control plane, así que usa el **issuer público** (IP del LB de Keycloak).

```bash
# 1) El issuer debe ser el público: ajusta KC_HOSTNAME y reinicia Keycloak.
#    (Los tokens pasan a tener iss=http://<KEYCLOAK_IP>/realms/jconf.)
kubectl -n keycloak set env deploy/keycloak KC_HOSTNAME="http://$KEYCLOAK_IP"
kubectl -n keycloak rollout status deploy/keycloak

# 2) Actualiza el issuer esperado por el agente (Cloud Run) y el BFF.
gcloud run services update agent-ai-quarkus --region us-central1 \
  --update-env-vars JWT_ISSUER="http://$KEYCLOAK_IP/realms/jconf"
kubectl -n mcp-system set env deploy/agent-bff JWT_ISSUER="http://$KEYCLOAK_IP/realms/jconf"

# 3) OIDC en el cluster.
gcloud container clusters update jconf-demo \
  --zone us-central1-a --project "$PROJECT_ID" \
  --enable-oidc \
  --issuer-url="http://$KEYCLOAK_IP/realms/jconf" \
  --client-id="kubernetes" \
  --username-claim="sub" \
  --groups-claim="groups"
```

> El issuer es **http** porque la demo usa IP (sin dominio/TLS). En producción
> sería `https://keycloak.<dominio>` y el cluster debe poder alcanzarlo.
> El BFF sigue pidiendo el JWKS al Service interno (puerto 80); el `iss` del
> token es el público.

## 2. Aplicar la config de los MCP

```bash
kubectl apply -f gcp/gke/passthrough/configmaps.yaml
kubectl -n mcp-system rollout restart deploy/k8s-mcp-read deploy/k8s-mcp-write
```

## 3. RBAC por usuario

Keycloak usa `sub` como username en Kubernetes. Obtén los `sub`:

```bash
curl -s -X POST "http://$KEYCLOAK_IP/realms/jconf/protocol/openid-connect/token" \
  -d grant_type=password -d client_id=agent-ai-client \
  -d username=operator -d password=jconf2026 | jq -r .access_token \
  | cut -d. -f2 | base64 -d 2>/dev/null | jq -r .sub
```

Y crea los bindings (namespace `apps` para la demo):

```yaml
apiVersion: rbac.authorization.k8s.io/v1
kind: RoleBinding
metadata:
  name: jconf-operator-edit
  namespace: apps
subjects:
  - kind: User
    name: "<sub-de-operator>"
    apiGroup: rbac.authorization.k8s.io
roleRef:
  apiGroup: rbac.authorization.k8s.io
  kind: ClusterRole
  name: edit
---
apiVersion: rbac.authorization.k8s.io/v1
kind: RoleBinding
metadata:
  name: jconf-developer-view
  namespace: apps
subjects:
  - kind: User
    name: "<sub-de-developer>"
    apiGroup: rbac.authorization.k8s.io
roleRef:
  apiGroup: rbac.authorization.k8s.io
  kind: ClusterRole
  name: view
```

## Resultado

- `operator`/`sre` pueden escalar `demo-scale`; `developer` recibe **403 del API
  server** (no del prompt).
- El JWT de Keycloak debe llevar la audience `kubernetes` (mapper del realm).
