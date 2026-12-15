# infra-gateway — borde del demo (Gateway API / Istio)

Punto de entrada del **plano de usuario** en kind: el borde que expone el REST del
agente (`experience-interface`) y Keycloak. La SPA (`front-ui`) ya no vive en el
clúster: se despliega en Cloud Run (`gcp/cloudrun/`). No hay validación JWT aquí; la
authN/authZ del agente la aplica su sidecar (`k8s/mesh/agent/`). El plano de datos MCP
tiene su propio gateway en [`../mcp-gateway/`](../mcp-gateway/).

| Ruta | Backend | Namespace |
|---|---|---|
| `/jconfperu/*` | `agent-ai-quarkus:8080` | `experience-interface` |
| `/realms/*` | `keycloak:8080` | `keycloak` |

```
Browser / Postman / vite dev ──► port-forward :9090 ──► infra-gateway-istio
                                                            ├── /jconfperu → agent-ai-quarkus
                                                            └── /realms    → keycloak
```

## Aplicar (en orden)

```bash
C="--context kind-k8s-demos-cluster"
kubectl $C apply -f k8s/infra-gateway/namespace.yaml
kubectl $C apply -f k8s/infra-gateway/gateway.yaml
kubectl $C apply -f k8s/infra-gateway/referencegrant-agent.yaml -f k8s/infra-gateway/referencegrant-keycloak.yaml
kubectl $C apply -f k8s/infra-gateway/httproute-agent.yaml -f k8s/infra-gateway/httproute-keycloak.yaml
```

## Verificar

```bash
kubectl $C -n istio-ingress-infra get gateway,httproute
kubectl $C -n istio-ingress-infra describe gateway infra-gateway   # Accepted / Programmed
kubectl $C -n istio-ingress-infra get httproute -o wide            # ver hostnames/backends
```

`ExternalIP` del Gateway queda `<pending>` en kind (no hay LoadBalancer); el acceso
es por **port-forward** al Service que crea Istio:

```bash
kubectl $C -n istio-ingress-infra port-forward svc/infra-gateway-istio 9090:80
# o: k8s/scripts/port-forward-gateway.sh
```

## Notas

- `ReferenceGrant` en `experience-interface` y `keycloak`: Gateway API exige permiso
  explícito para un `backendRef` cross-namespace.
- El `AuthorizationPolicy` del agente exige el principal mTLS
  `cluster.local/ns/istio-ingress-infra/sa/infra-gateway-istio`; la NetworkPolicy de
  `experience-interface` solo admite tráfico del pod `infra-gateway-istio` de este
  namespace.
