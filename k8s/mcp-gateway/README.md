# mcp-gateway — plano de datos MCP (Istio)

Gateway dedicado a enrutar el tráfico MCP. Vive en `mcp-system` y escucha en
`:8080`, separado del `front-gateway` de la UI (`front-apps:80`) para que las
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

## Defensa en profundidad (opcional)

El gateway es la primera capa; con `k8s/mesh/` la validación se repite **en el
sidecar del pod destino**:

- `RequestAuthentication` + `AuthorizationPolicy` por pod: solo el principal
  `cluster.local/ns/mcp-system/sa/mcp-gateway-istio` con rol válido.
- `PeerAuthentication STRICT` por workload + `DestinationRule ISTIO_MUTUAL`.

Ver [`../mesh/README.md`](../mesh/README.md). Sin eso, el gateway es la única
capa de authN/authZ.

## Límites conocidos

- **Sin allowlist por tool**: Envoy no inspecciona el JSON-RPC a nivel de gateway.
  El filtrado por tool lo hacen `read_only`/`disabled_tools` de cada MCP server y
  el RBAC del clúster.
- **Una réplica por MCP**: las sesiones MCP (`Mcp-Session-Id`) son stateful. Si se
  escala, añadir `DestinationRule` con `consistentHash` por ese header.
- **mTLS**: `mcp-system` no tiene `PeerAuthentication` STRICT. Si se activara, el
  gateway no podría hablar HTTP plano con los MCP (no tienen sidecar).
- **`EXTERNAL-IP`**: el Service `mcp-gateway-istio` es `LoadBalancer` y en kind
  queda `<pending>`; se usa el ClusterIP y port-forward.
