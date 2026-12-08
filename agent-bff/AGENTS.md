# agent-bff

Capa **pública** del plano de datos del clúster. Es un proxy MCP autenticado que
valida el JWT de Keycloak, aplica una allowlist de tools y reenvía la petición a
los servidores MCP internos (ClusterIP) con el token del usuario.

## Por qué existe

El agente corre en Cloud Run, fuera del clúster. Para llegar a los MCP sin
exponerlos directamente, este BFF es la única superficie de entrada, con:

- **Autenticación** SmallRye JWT (realm `jconf`).
- **Autorización por rol**: `/mcp/read` (developer/operator/sre) · `/mcp/write`
  (operator/sre).
- **Allowlist de tools** (nada destructivo aunque el MCP cambie).
- **Auditoría** (usuario, servidor, tool, trace_id) y `traceparent` reenviado.

## Endpoints

| Método | Ruta | Descripción |
|---|---|---|
| `POST` | `/mcp/read` | Proxy MCP read-only (Streamable HTTP) |
| `POST` | `/mcp/write` | Proxy MCP escritura no destructiva |
| `GET` | `/healthz` | Health (sin token) |

## Configuración

| Variable | Uso |
|---|---|
| `JWT_PUBLIC_KEY_LOCATION` | JWKS de Keycloak (interno en GKE) |
| `JWT_ISSUER` | issuer del realm (`KC_HOSTNAME`) |
| `MCP_READ_URL` / `MCP_WRITE_URL` | Services internos `/mcp` |
| `app.mcp.timeout` | timeout del proxy (120s) |

## Build (native)

```bash
mvn -DskipTests package -Dnative -Dquarkus.native.container-build=true
docker build -t agent-bff:latest .
```
