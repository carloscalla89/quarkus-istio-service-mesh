# JConf Perú 2026 — Agente de IA para Kubernetes (Quarkus + MCP)

Demo de un **agente de IA** sobre Quarkus que interactúa con Kubernetes a través
de dos **MCP server** (lectura y escritura), con un **MCP gateway** (Istio) en el
medio que valida el JWT por ruta y rol, un `NetworkPolicy` que hace que ese
gateway sea el único camino a los servidores MCP, y **la autenticación del propio
agente resuelta en el sidecar de Istio** (el microservicio no valida la firma).

## Estructura

| Carpeta | Contenido |
|---|---|
| [`agent-ai-quarkus/`](agent-ai-quarkus/) | Microservicio Quarkus (Clean Architecture) con dos agentes `@AiService` |
| [`k8s-ui/`](k8s-ui/) | SPA React + Vite que muestra la interacción MCP y los estados del clúster |
| [`k8s/`](k8s/) | Manifiestos: namespaces, RBAC, MCP servers, `mcp-gateway`, NetworkPolicy, agente, frontend y Gateway API |
| [`gcp/`](gcp/) | Despliegue GCP: GKE Standard (zonal), Cloud Run, Secret Manager, Scheduler y scripts de despliegue |
| [`keycloak/`](keycloak/) | Preconfiguración del realm `jconf` (usuarios developer/operator/sre) |
| [`docs/`](docs/) | Diagramas de arquitectura y componentes (Mermaid) |
| [`AGENTS.md`](AGENTS.md) | Guía para agentes de código y convenciones del repo |

## Arquitectura (resumen)

```
Navegador ─► front-gateway (Istio, ns front-apps)
              ├── /          ─► k8s-ui (SPA React)
              ├── /jconfperu  ─► agent-ai-quarkus (ns experience-interface)
              └── /realms    ─► Keycloak (realm jconf)
                                    ▲
                                    └── JWKS (validación JWT del sidecar)

agent-ai-quarkus ──(Bearer JWT)──► mcp-gateway (Istio, ns mcp-system :8080)
                                      ├── /mcp/read  ─► k8s-mcp-read  (read_only)
                                      └── /mcp/write ─► k8s-mcp-write (sin delete/exec)
                                    mTLS STRICT + jwt_authn + rbac en los sidecars
                                    NetworkPolicy default-deny: solo el gateway llega a los MCP
    agent-ai-quarkus ──► Gemini (gemini-3.8-flash · gemini-embedding-001)
                     ──► Neon PostgreSQL (memoria + pgvector)
                     ──► documents/*.md (RAG, 8 docs)
```

Detalle completo en [`docs/architecture.md`](docs/architecture.md).

## GCP (Cloud Run + GKE Standard zonal)

La misma demo desplegada en Google Cloud: front y agente en **Cloud Run** (agente
native), MCP + Keycloak + un **Gateway interno (GKE Gateway API)** en **GKE Standard (zonal)**,
Neon como base de datos y Secret Manager/Cloud Scheduler como plataforma.
Guía: [`gcp/README.md`](gcp/README.md); diagrama: [`docs/gcp-architecture.md`](docs/gcp-architecture.md).

## Puesta en marcha

### 1. Clúster local (kind `k8s-demos`)

```bash
# Namespaces + RBAC + los dos MCP servers
kubectl --context kind-k8s-demos-cluster apply -f k8s/namespace.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/experience-interface/namespace.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/frontend/namespace.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/rbac
kubectl --context kind-k8s-demos-cluster apply -f k8s/mcp-read
kubectl --context kind-k8s-demos-cluster apply -f k8s/mcp-write

# Gateways (routing MCP + routing de la UI)
kubectl --context kind-k8s-demos-cluster apply -f k8s/mcp-gateway
kubectl --context kind-k8s-demos-cluster apply -f k8s/front-gateway

# Mesh: sidecars (2/2) en ambos namespaces + RequestAuthentication/AuthorizationPolicy
# + PeerAuthentication STRICT global + mTLS
./k8s/scripts/enable-mesh-mcp.sh
kubectl --context kind-k8s-demos-cluster apply -R -f k8s/mesh

# Aislamiento de red: default deny + allowlist (al final)
kubectl --context kind-k8s-demos-cluster apply -f k8s/networkpolicy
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
kubectl --context kind-k8s-demos-cluster -n experience-interface create secret generic gemini-api-key \
  --from-literal=GEMINI_API_KEY=<tu-clave>

# 1b) Conexión a PostgreSQL (Neon) para memoria y RAG (una sola vez)
kubectl --context kind-k8s-demos-cluster -n experience-interface create secret generic neon-db \
  --from-literal=DB_URL='jdbc:postgresql://<host>/conversational?sslmode=require&channelBinding=require' \
  --from-literal=DB_USER='<usuario>' \
  --from-literal=DB_PASSWORD='<password>'

# 1c) Credenciales del cliente de servicio (client_credentials) para el poller
kubectl --context kind-k8s-demos-cluster -n experience-interface create secret generic keycloak-service-client \
  --from-literal=CLIENT_SECRET='<secret del cliente agent-service>'

# 2) Build + carga de imagen en kind
cd agent-ai-quarkus && mvn package -DskipTests
docker build -t agent-ai-quarkus:latest .
kind load docker-image agent-ai-quarkus:latest --name k8s-demos-cluster

# 3) Desplegar
kubectl --context kind-k8s-demos-cluster apply -f k8s/experience-interface/
```

### 4. Desplegar la UI + Gateway API

```bash
# Namespace front-apps + SPA + Gateway/Routes
kubectl --context kind-k8s-demos-cluster apply -f k8s/frontend/namespace.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/frontend/deployment.yaml -f k8s/frontend/service.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/front-gateway/gateway.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/front-gateway/referencegrant-agent.yaml -f k8s/front-gateway/referencegrant-keycloak.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/front-gateway/httproute-ui.yaml -f k8s/front-gateway/httproute-api.yaml -f k8s/front-gateway/httproute-keycloak.yaml

# Imagen de la UI en kind (si cambió el código)
cd k8s-ui && npm run build && docker build -t k8s-ui:latest .
kind load docker-image k8s-ui:latest --name k8s-demos-cluster
cd ..
```

### 5. Probar (UI y Postman)

```bash
cd k8s/scripts
./port-forward-gateway.sh      # 9090 (UI + /jconfperu)
./port-forward-keycloak.sh     # 8090 (tokens)
```

- **UI:** abre **http://localhost:9090/** → login (operator/jconf2026) → chat, estado del
  clúster y operaciones. Todo pasa por el Gateway API.
- **MCP gateway:** `http://localhost:9091/mcp/read` y `/mcp/write` con
  `Authorization: Bearer <token>` (script `port-forward-mcp-gateway.sh`).
- **Postman:** importa la colección y el entorno (requests de `Auth`, `/query`,
  `/operate`, `5. Diagnóstico (demo)`, `6. Conocimiento (RAG)` y `7. Guardrails`).

> Si el puerto 8080 del host está ocupado: `AGENT_PORT=18080 ./port-forward-agent.sh`.
> Más opciones en [`k8s/scripts/README.md`](k8s/scripts/README.md).

## Endpoints

Root path: `/jconfperu/api/v1/agent-ai-quarkus`.

| Método | Ruta | Roles | Descripción |
|---|---|---|---|
| `POST` | `/query` | developer, operator, sre | Consulta de solo lectura |
| `POST` | `/operate` | operator, sre | Operación de escritura (`confirm: true`) |
| `POST` | `/knowledge` | developer, operator, sre | Preguntas sobre fundamentos de Kubernetes (RAG) |

Todos requieren el header `traceparent`.

## Memoria, RAG, caché y guardrails

- **Memoria persistente** (Neon PostgreSQL + Panache/Flyway): cada request lleva
  `conversationId`; el `memoryId` es `usuario:conversación`, así que la memoria está
  aislada por rol/usuario y sobrevive a reinicios.
- **RAG** (`POST /knowledge`): 8 documentos de Kubernetes en `agent-ai-quarkus/src/main/resources/documents/`,
  embeddings de Gemini (`gemini-embedding-001`, 768 dims) en pgvector; el read agent
  también recibe contexto RAG.
- **Caché + snapshot**: `agent_response_cache` guarda respuestas por 60s (hit → **0 tokens**);
  `cluster_snapshot` lo alimenta el poller desde MCP cada 15s y el read agent responde
  estados desde la BD. `/operate` invalida el caché y refresca el snapshot.
- **Tokens**: cada respuesta trae `data.cache` (`HIT`/`MISS`/`NONE`) y `data.tokens`
  (`input`, `output`, `total`); la UI muestra `↑↓` por turno y el total de la sesión.
- **Guardrails**: entrada (prompt injection, tamaño, intención destructiva) → **422**;
  salida (redacción de JWT/claves/contraseñas). Ver [`docs/architecture.md`](docs/architecture.md).

Guion del talk: [`docs/presentation-outline.md`](docs/presentation-outline.md).
Para la demo de escritura: `k8s/demo/demo-scale.yaml` (Deployment de 1 réplica en `default`).
