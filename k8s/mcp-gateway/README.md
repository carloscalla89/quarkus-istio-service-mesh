# mcp-gateway — plano de datos MCP (Istio)

Gateway dedicado a enrutar el tráfico MCP. Vive en `mcp-system` y escucha en
`:8080`, separado del `infra-gateway` de la UI (`istio-ingress-infra:80`) para que las
políticas JWT no afecten a `/jconfperu` ni a `/realms`.

```
agente / Postman ──► mcp-gateway-istio.mcp-system:8080
                       RequestAuthentication (JWKS Keycloak)
                       AuthorizationPolicy por path y rol
                       ├── /mcp/read  ─(rewrite /mcp)→ k8s-mcp-read:9001
                       └── /mcp/write ─(rewrite /mcp)→ k8s-mcp-write:9002
                       NetworkPolicy: solo los pods del gateway
```

| Path | Backend | Roles (`realm_access.roles`) |
|---|---|---|
| `/mcp/read` | `k8s-mcp-read:9001` | `developer`, `operator`, `sre` |
| `/mcp/write` | `k8s-mcp-write:9002` | `operator`, `sre` |

## Recursos

| Archivo | Qué hace |
|---|---|
| `gateway.yaml` | `Gateway mcp-gateway`, listener HTTP `:8080`, rutas solo del mismo namespace |
| `httproute-mcp-read.yaml` | `/mcp/read` → `k8s-mcp-read:9001`, rewrite a `/mcp`, `timeouts: 0s` |
| `httproute-mcp-write.yaml` | `/mcp/write` → `k8s-mcp-write:9002`, rewrite a `/mcp`, `timeouts: 0s` |

La seguridad (authN/authZ) del gateway ya no vive aqui: se agrupa con el resto de
la malla en `k8s/mesh/mcp-gateway/` (`requestauthentication-keycloak.yaml`,
`authorizationpolicy-mcp.yaml`, `envoyfilter-json-errors-mcp-gateway.yaml`).

No hace falta `ReferenceGrant`: las HTTPRoute están en el mismo namespace que los
backends (`allowedRoutes: from Same`).

## Aplicar

```bash
C="--context kind-k8s-demos-cluster"
kubectl $C apply -f k8s/mcp-gateway/
kubectl $C apply -R -f k8s/mesh/          # políticas del gateway y de los MCP
kubectl $C apply -f k8s/networkpolicy/    # default deny + allowlist
```

## Probar

```bash
# 9091 -> 8080
cd k8s/scripts && ./port-forward-mcp-gateway.sh &

TOKEN=$(curl -s -X POST http://localhost:8090/realms/jconf/protocol/openid-connect/token \
  -d grant_type=password -d client_id=agent-ai-client \
  -d username=operator -d password=jconf2026 | python -c "import sys,json;print(json.load(sys.stdin)['access_token'])")

BODY='{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-11-25","capabilities":{},"clientInfo":{"name":"curl","version":"1"}}}'
curl -i -X POST localhost:9091/mcp/read \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -H 'Accept: application/json, text/event-stream' -d "$BODY"
```

Resultados esperados:

| Caso | Código |
|---|---|
| sin token | `403` |
| token inválido/expirado | `401` |
| `developer` → `/mcp/read` | `200` |
| `developer` → `/mcp/write` | `403` |
| `operator` o `sre` → `/mcp/write` | `200` |

Los `401/403` llevan cuerpo JSON con la forma del `ErrorResponseDto`
(`timestamp`, `status`, `error`, `message`, `path`, `errors`) y un mensaje
genérico: lo inyecta `k8s/mesh/envoyfilter-json-errors-mcp-gateway.yaml`
(aplicado junto con el resto de `k8s/mesh/`). El detalle de qué política lo negó
queda en el access log de Envoy (`response_code_details`), no en la respuesta.

## Token de servicio (poller)

El `ClusterSnapshotPoller` del agente no tiene usuario en contexto: usa
`client_credentials` con el cliente `agent-service` (rol `developer`). Sus
credenciales van en el Secret `keycloak-service-client`. Sin él, el gateway
responde `403` y el snapshot deja de refrescarse.

## Identidad de workload vs identidad de usuario

El gateway aplica `requestPrincipals` y los MCP servers `principals`: son dos
identidades distintas y complementarias, no dos formas de escribir lo mismo.

| | `requestPrincipals` (aquí, en el gateway) | `principals` (en los MCP servers) |
|---|---|---|
| Identidad | **Del usuario** que trae el JWT | **Del workload** que abre la conexión (mTLS) |
| Origen | `sub` del token validado por `RequestAuthentication` | Certificado del cliente (`cluster.local/ns/<ns>/sa/<sa>`) |
| `["*"]` | cualquier petición con un JWT **válido** del realm `jconf` | — |
| Requiere | `RequestAuthentication` en el listener del gateway | mTLS STRICT entre gateway y MCP |
| Sin ello | sin token → principal vacío → `403` (token inválido → `401`) | sin certificado → principal vacío → `403` |

- **En el gateway** el cliente es variable (agente, `curl`, Postman por
  port-forward): se exige un **usuario autenticado con el rol del path**. Fijar
  `principals` aquí rompería a los clientes fuera de la malla (no tienen
  certificado) y es innecesario: el gateway es el borde de confianza del plano MCP.
- **En el MCP server** el único llamador legítimo es el pod del gateway, así que se
  fija su identidad criptográfica. Aunque otro pod de la malla (el propio agente o
  un pod comprometido) se saltara la NetworkPolicy con un JWT válido, su
  certificado no es `sa/mcp-gateway-istio` → `403`. Eso frena el movimiento
  lateral; `namespaces`/`serviceAccounts` no sirven porque se basan en labels.
- **El agente combina ambas** (`k8s/mesh/agent/authorizationpolicy-agent.yaml`):
  `principals` (solo `sa/infra-gateway-istio`) **+** `requestPrincipals` **+** rol.
- La condición por rol (`request.auth.claims[realm_access][roles]`) necesita JWT: en
  el MCP funciona porque el gateway reenvía el token (`forwardOriginalToken: true`)
  y el pod destino tiene su propio `RequestAuthentication`.

## Defensa en profundidad (activa en el demo)

El gateway es el borde; con `k8s/mesh/` la validación se repite **en el sidecar del
pod destino** (el demo la aplica por defecto):

- `RequestAuthentication` + `AuthorizationPolicy` por pod: solo el principal
  `cluster.local/ns/mcp-system/sa/mcp-gateway-istio` con rol del realm.
- `PeerAuthentication STRICT` mesh-wide (`istio-system/default`) + `DestinationRule
  ISTIO_MUTUAL` explícito hacia cada MCP.

Ver [`../mesh/README.md`](../mesh/README.md). Sin `k8s/mesh/` el gateway es la
única capa de authN/authZ y solo queda la NetworkPolicy como control de red.

## Límites conocidos

- **Sin allowlist por tool**: Envoy no inspecciona el JSON-RPC a nivel de gateway.
  El filtrado por tool lo hacen `read_only`/`disabled_tools` de cada MCP server y
  el RBAC del clúster.
- **Una réplica por MCP**: las sesiones MCP (`Mcp-Session-Id`) son stateful. Si se
  escala, añadir `DestinationRule` con `consistentHash` por ese header.
- **mTLS**: los gateways **no llevan sidecar** (son Envoy), así que el
  `PeerAuthentication` global no les aplica; el tramo agente → mcp-gateway es
  HTTP + JWT (el gateway es el borde de confianza). El tramo **gateway → MCP sí es
  mTLS STRICT**, y por eso el MCP ve el principal `sa/mcp-gateway-istio`. Si se
  revierte la malla (`enable-mesh-mcp.sh --revert`) los MCP pierden el sidecar y las
  políticas basadas en `principals` dejan de aplicarse: solo queda la NetworkPolicy.
- **`EXTERNAL-IP`**: el Service `mcp-gateway-istio` es `LoadBalancer` y en kind
  queda `<pending>`; se usa el ClusterIP y port-forward.
