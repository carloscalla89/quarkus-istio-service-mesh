# scripts — port-forward del demo

Scripts para exponer en local los servicios del clúster (kind `k8s-demos-cluster`)
sin depender de Ingress. Son solo `.sh` (Git Bash o WSL en Windows).

| Script | Destino | Puerto local → remoto |
|---|---|---|
| `port-forward-gateway.sh` | `svc/infra-gateway-istio` (ns `istio-ingress-infra`) | **9090** → 80 |
| `port-forward-mcp-gateway.sh` | `svc/mcp-gateway-istio` (ns `mcp-system`) | **9091** → 8080 |
| `port-forward-keycloak.sh` | `svc/keycloak` (ns `keycloak`) | **8090** → 8080 |
| `port-forward-agent.sh` | `svc/agent-ai-quarkus` (ns `experience-interface`) | **8080** → 8080 |
| `enable-mesh-mcp.sh` | etiqueta e inyecta sidecars en `mcp-system` y `experience-interface` (`2/2`); `--revert` vuelve a `1/1` | — |

> **Importante (PoC de authN en la malla)**: el `agent-ai-quarkus` valida el JWT en
> su **sidecar** de Istio. `kubectl port-forward` conecta por **loopback dentro del
> pod** y el sidecar no intercepta loopback, así que por `:8080` la petición llega
> sin `x-jwt-payload` y la app responde **401**. Para usar el agente desplegado, el
> camino es el **gateway (`:9090`)**. El `:8080` queda solo para depurar sin malla.
>
> El port-forward a los MCP (`k8s-mcp-read`/`k8s-mcp-write`) **ya no existe**: la
> NetworkPolicy solo permite la entrada desde los pods del `mcp-gateway`; el único
> camino es `:9091` (y exige `Authorization: Bearer <token>`).

## Qué levantar según lo que quieras probar

### 1) Agente en local (`mvn quarkus:dev`)

El agente corre en tu máquina (`:8080`), pero las dependencias viven en el clúster:
Keycloak (JWKS/tokens) y el `mcp-gateway` (las tools MCP). **No** levantes el
agente desplegado para esto.

```bash
# terminal 1 — dependencias en el clúster
cd k8s/scripts
./port-forward-keycloak.sh      # 8090: JWKS + tokens
./port-forward-mcp-gateway.sh   # 9091: tools MCP (/mcp/read y /mcp/write)

# terminal 2 — el agente en local
cd agent-ai-quarkus
# una sola vez: plantilla de secretos locales (el archivo real está en .gitignore)
mkdir -p config && cp local.properties.example config/local.properties
# edita config/local.properties:
#   - quarkus.langchain4j.ai.gemini.api-key=...
#   - app.keycloak.client-secret=...   (solo si quieres que el poller se autentique)
mvn quarkus:dev
```

Si prefieres no crear el archivo, las mismas claves funcionan como variables de
entorno (`GEMINI_API_KEY`, `KEYCLOAK_CLIENT_SECRET`, ...): el `.properties` solo
traduce `${VAR}`.

Notas del perfil `dev`:
- **PostgreSQL**: Dev Services levanta un contenedor (necesita Docker). El RAG
  necesita pgvector; si la imagen por defecto del Dev Service no lo trae, añade
  `-Dquarkus.datasource.devservices.image-name=pgvector/pgvector:pg16`.
- **JWT**: en dev la app **no valida** (PoC: la authN vive en la malla);
  `app.security.require-mesh-identity=false`, así que la identidad cae a
  `anonymous` y la memoria se guarda como `anonymous:<conversationId>`.
- **URL**: `http://localhost:8080/jconfperu/api/v1/agent-ai-quarkus/...` con
  `traceparent` obligatorio (sin él → `400`). Puedes usar Postman apuntando
  `baseUrl` a `http://localhost:8080/...`.

### 2) Agente ya desplegado en kind

Necesitas el gateway (entrada con malla) y Keycloak para obtener tokens.

```bash
cd k8s/scripts
./port-forward-gateway.sh       # 9090: /jconfperu + /realms
./port-forward-keycloak.sh      # 8090: tokens para Postman/curl
# opcional: ./port-forward-mcp-gateway.sh   # 9091: probar /mcp/read y /mcp/write directo
```

- **URL del agente**: `http://localhost:9090/jconfperu/api/v1/agent-ai-quarkus`
- **Postman**: colección `agent-ai-quarkus/postman/agent-direct.*` (su entorno ya
  apunta a `:9090`).
- **No uses `:8080`** para esto: sin `x-jwt-payload` responde `401`.
- Los `401/403` de autenticación los devuelve Envoy (JSON con forma de
  `ErrorResponseDto` y mensaje genérico, ver `k8s/mesh/agent/envoyfilter-json-errors-agent.yaml`),
  no la app.

### 3) Aplicación front (`front-ui`)

La SPA ya no se despliega en el clúster: vive en **Cloud Run**
(`gcp/cloudrun/`). Para desarrollo local se usa su servidor de Vite, que hace proxy
de `/jconfperu` y `/realms` al borde de kind en `localhost:9090`:

```bash
# terminal 1 — borde de kind (agente + Keycloak)
cd k8s/scripts && ./port-forward-gateway.sh       # 9090

# terminal 2 — SPA en modo dev
cd front-ui && npm install && npm run dev         # http://localhost:5173
```

- Abre **http://localhost:5173/** y entra con `operator` / `jconf2026`
  (también `developer` y `sre`).
- No hace falta `:8090`: el navegador obtiene el token por `/realms` a través de
  `:9090`.

## Puertos configurables

Si el puerto por defecto está ocupado, cambia solo el puerto **local**:

```bash
AGENT_PORT=18080     ./port-forward-agent.sh
KC_PORT=9091         ./port-forward-keycloak.sh   # ojo con choques
MCP_GW_PORT=19091    ./port-forward-mcp-gateway.sh
GATEWAY_PORT=19090   ./port-forward-gateway.sh
```

## Variables de entorno (bash)

| Variable | Por defecto | Uso |
|---|---|---|
| `KCTX` | `kind-k8s-demos-cluster` | contexto de kubectl |
| `NAMESPACE` | `experience-interface` | namespace del agente (el de mcp-gateway es fijo) |
| `AGENT_PORT` | `8080` | puerto local del agente |
| `KC_NAMESPACE` | `keycloak` | namespace de Keycloak |
| `KC_PORT` | `8090` | puerto local de Keycloak |
| `MCP_GW_PORT` | `9091` | puerto local del mcp-gateway |
| `GATEWAY_PORT` | `9090` | puerto local del `infra-gateway` (borde) |

## URLs resultantes

- **Front local (vite dev):** `http://localhost:5173/` → proxy a `:9090`
- Agente (borde, con malla): `http://localhost:9090/jconfperu/api/v1/agent-ai-quarkus/...`
- Agente (directo, sin malla): `http://localhost:8080/jconfperu/api/v1/agent-ai-quarkus/...` → `401` con la malla activa (solo para depurar)
- Keycloak (directo): `http://localhost:8090/realms/jconf/protocol/openid-connect/token`
- MCP (vía `mcp-gateway`): `http://localhost:9091/mcp/read` y `/mcp/write` (requieren `Authorization: Bearer <token>`)
- También a través del Gateway: `http://localhost:9090/jconfperu/...` y `http://localhost:9090/realms/jconf`
