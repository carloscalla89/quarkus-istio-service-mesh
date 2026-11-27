# JConf Perú 2026 — Agente de IA para Kubernetes (Quarkus + MCP)

Demo de un **agente de IA** sobre Quarkus que interactúa con Kubernetes a través
de un **MCP server**, separando **lectura** y **escritura** en cuatro capas de
defensa (JWT → MCP server → agente → RBAC).

## Estructura

| Carpeta | Contenido |
|---|---|
| [`agent-ai-quarkus/`](agent-ai-quarkus/) | Microservicio Quarkus (Clean Architecture) con dos agentes `@AiService` |
| [`agent-ui/`](agent-ui/) | SPA React + Vite que muestra la interacción MCP y los estados del clúster |
| [`k8s/`](k8s/) | Manifiestos: namespaces, RBAC, MCP servers, agente, frontend y Gateway API |
| [`keycloak/`](keycloak/) | Preconfiguración del realm `jconf` (usuarios developer/operator/sre) |
| [`docs/`](docs/) | Diagramas de arquitectura y componentes (Mermaid) |
| [`AGENTS.md`](AGENTS.md) | Guía para agentes de código y convenciones del repo |

## Arquitectura (resumen)

```
Navegador ─► Gateway API (Istio, ns front-apps)
              ├── /          ─► agent-ui (SPA React)
              ├── /mitocode  ─► agent-ai-quarkus ──(MCP)──► k8s-mcp-read  (read_only)
              │                                      └──► k8s-mcp-write (sin delete/exec)
              └── /realms    ─► Keycloak (realm jconf)
                                    ▲
                                    └── JWKS (validación JWT del agente)
                      Gemini (gemini-3.8-flash)
```

Detalle completo en [`docs/architecture.md`](docs/architecture.md).

## Puesta en marcha

### 1. Clúster local (kind `k8s-demos`)

```bash
# RBAC + namespace + los dos MCP servers
kubectl --context kind-k8s-demos-cluster apply -f k8s/namespace.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/rbac
kubectl --context kind-k8s-demos-cluster apply -f k8s/mcp-read
kubectl --context kind-k8s-demos-cluster apply -f k8s/mcp-write
```

### 2. Realm `jconf` en Keycloak

El clúster ya trae Keycloak en el namespace `keycloak`. Importa el realm (ver
[`keycloak/README.md`](keycloak/README.md)):

```bash
kubectl --context kind-k8s-demos-cluster -n keycloak port-forward svc/keycloak 8090:8080 &
# ... POST /admin/realms con keycloak/realm-jconf.json (documentado en keycloak/README.md)
```

### 3. Agente

```bash
# 1) API key de Gemini (una sola vez)
kubectl --context kind-k8s-demos-cluster -n mcp-system create secret generic gemini-api-key \
  --from-literal=GEMINI_API_KEY=<tu-clave>

# 2) Build + carga de imagen en kind
cd agent-ai-quarkus && mvn package -DskipTests
docker build -t agent-ai-quarkus:latest .
kind load docker-image agent-ai-quarkus:latest --name k8s-demos-cluster

# 3) Desplegar
kubectl --context kind-k8s-demos-cluster apply -f k8s/agent/deployment.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/agent/service.yaml
```

### 4. Desplegar la UI + Gateway API

```bash
# Namespace front-apps + SPA + Gateway/Routes
kubectl --context kind-k8s-demos-cluster apply -f k8s/frontend/namespace.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/frontend/deployment.yaml -f k8s/frontend/service.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/gateway/gateway.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/gateway/referencegrant-agent.yaml -f k8s/gateway/referencegrant-keycloak.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/gateway/httproute-ui.yaml -f k8s/gateway/httproute-api.yaml -f k8s/gateway/httproute-keycloak.yaml

# Imagen de la UI en kind (si cambió el código)
cd agent-ui && npm run build && docker build -t agent-ui:latest .
kind load docker-image agent-ui:latest --name k8s-demos-cluster
cd ..
```

### 5. Probar (UI y Postman)

```bash
cd k8s/scripts
./port-forward-all.sh          # Windows: .\port-forward-all.ps1
```

- **UI:** abre **http://localhost:9090/** → login (operator/jconf2026) → chat, estado del
  clúster y operaciones. Todo pasa por el Gateway API.
- **Postman:** importa la colección y el entorno (requests de `Auth`, `/query`,
  `/operate` y `5. Diagnóstico (demo)`).

> Si el puerto 8080 del host está ocupado: `AGENT_PORT=18080 ./port-forward-agent.sh`.
> Más opciones en [`k8s/scripts/README.md`](k8s/scripts/README.md).

## Endpoints

Root path: `/mitocode/api/v1/agent-ai-quarkus`.

| Método | Ruta | Roles | Descripción |
|---|---|---|---|
| `POST` | `/query` | developer, operator, sre | Consulta de solo lectura |
| `POST` | `/operate` | operator, sre | Operación de escritura (`confirm: true`) |

Todos requieren el header `traceparent`.
