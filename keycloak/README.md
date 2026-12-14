# Keycloak — realm `jconf`

El realm `jconf` usa el cliente `agent-ai-client` (público, con *direct access
grants*), el cliente confidencial `agent-service` (`client_credentials`) y los
tres usuarios/roles que separan los permisos del agente:

| Usuario | Rol | Puede |
|---|---|---|
| `developer` | developer | solo `/query` (lectura) |
| `operator` | operator | `/query` y `/operate` |
| `sre` | sre | `/query` y `/operate` |

| Cliente | Tipo | Rol del service account |
|---|---|---|
| `agent-ai-client` | público (`password`) | — (el token lleva el rol del usuario) |
| `agent-service` | confidencial (`client_credentials`, secret `agent-service-secret`) | `developer` — solo lo usa el poller del snapshot |

Contraseña de los tres (solo para el demo): `jconf2026`.

## Contexto (importante)

El clúster `k8s-demos` **ya tiene Keycloak corriendo** en el namespace `keycloak`
(StatefulSet `keycloak`, versión 26.8.2, respaldado por PostgreSQL). Por eso aquí
**no** hay `namespace.yaml` ni `deployment.yaml`: el demo **reutiliza** esa
instancia en lugar de levantar una nueva (la instrucción fue "crear el namespace
solo si no existiera", y ya existe).

## Importar el realm (idempotente)

Con el admin de Keycloak expuesto por port-forward:

```bash
# 1) Exponer Keycloak en localhost:8090
kubectl --context kind-k8s-demos-cluster -n keycloak port-forward svc/keycloak 8090:8080 &

# 2) Importar el realm (crea o actualiza). Se re-aplica sin problema.
curl -s -X POST "http://localhost:8090/realms/master/protocol/openid-connect/token" \
  -d "grant_type=password" -d "client_id=admin-cli" \
  -d "username=admin" -d "password=admin" \
  | python -c "import sys,json;print(json.load(sys.stdin)['access_token'])" > /tmp/admin_token

# Importar el realm jconf
curl -s -X POST "http://localhost:8090/admin/realms" \
  -H "Authorization: Bearer $(cat /tmp/admin_token)" \
  -H "Content-Type: application/json" \
  -d @realm-jconf.json | head -c 500
```

> El admin por defecto del Keycloak del clúster es `admin`/`admin` (ver Secret
> `keycloak-admin-credentials`). Cámbialo en un entorno real.

## Obtener un token por rol (Postman)

```
POST {keycloakBaseUrl}/realms/jconf/protocol/openid-connect/token
Content-Type: application/x-www-form-urlencoded

grant_type=password&client_id=agent-ai-client&username=operator&password=jconf2026
```

## Nota sobre el issuer (realm de validación)

El StatefulSet de Keycloak fija `KC_HOSTNAME` al hostname interno
(`http://keycloak.keycloak.svc.cluster.local:8080`), por lo que el `iss` del token
es esa URL interna. El agente valida con:

- **JWKS**: `http://keycloak.keycloak.svc.cluster.local:8080/realms/jconf/protocol/openid-connect/certs`
- **Issuer**: `http://keycloak.keycloak.svc.cluster.local:8080/realms/jconf`

En local (agente fuera del clúster) el JWKS se pide por `localhost:8090` (el
port-forward) pero el issuer se mantiene en la URL interna, para que el mismo token
funcione en ambos escenarios.
