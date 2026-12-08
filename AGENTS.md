# AGENTS.md — guía del repositorio

Instrucciones para cualquier agente de código (o persona) que trabaje en este repo.
Demo para el JConf Perú 2026.

## Propósito

Agente de IA sobre Quarkus que opera un clúster Kubernetes vía MCP server con
separación de lectura/escritura, autenticación Keycloak (SmallRye JWT), proveedor
LLM Gemini, memoria persistente en PostgreSQL (Neon), RAG sobre documentación de
Kubernetes y guardrails de entrada/salida.

## Mapa del repositorio

| Ruta | Qué es | Reglas |
|---|---|---|
| `agent-ai-quarkus/` | Módulo Quarkus (Clean Architecture, memoria + RAG + guardrails) | No meter manifiestos k8s aquí; los documentos RAG van en `src/main/resources/documents/` |
| `agent-ui/` | SPA React + Vite (frontend de la demo) | Sin librerías de UI; routing lo hace el Gateway API |
| `k8s/` | Manifiestos del clúster (mcp-system, RBAC, MCP servers, agente, front-apps, gateway, demo) | Un recurso por archivo |
| `keycloak/` | Realm `jconf` (JSON de preconfiguración) | Reutilizar el Keycloak existente (namespace `keycloak`); no crear otro |
| `docs/` | Diagramas Mermaid (`.mmd`) + Markdown | Mantener al día al cambiar la arquitectura |
| `agent-bff/` | Capa pública MCP para GCP (JWT + allowlist + proxy) | Native; solo para el despliegue GCP |
| `gcp/` | Infra GCP (GKE Standard (zonal), Cloud Run, Secret Manager, Scheduler, scripts de despliegue) | No mezclar con `k8s/` (kind) |

## Reglas de idioma

- **Inglés**: nombres de clases, paquetes, endpoints, métodos, variables, nombres
  de recursos Kubernetes (`k8s-mcp-read`, `mcp-edit`, `/query`, `ReadAgent`, ...).
- **Español**: comentarios de código (solo el "por qué"), Javadoc, `README.md`,
  `AGENTS.md`, descripciones OpenAPI y los *system prompts* de los agentes.

## Convenciones de arquitectura

- Clean Architecture (`domain` / `application` / `infrastructure`); `domain` son
  records y no dependen de frameworks.
- `GenericResponseDto<T>` para toda respuesta de éxito y `ErrorResponseDto` para
  todo error (construido por los exception mappers).
- Header `traceparent` (W3C) obligatorio en toda ruta de negocio: sin él → `400`.
- Seguridad del lado del servidor con `@RolesAllowed`; los roles llegan en
  `realm_access/roles` del JWT de Keycloak (realm `jconf`).
- **Memoria**: `memoryId = <usuario>:<conversationId>`; los AiService son
  `@ApplicationScoped` (si no, LangChain4j borra la memoria al terminar el request).
  La persistencia usa transacción propia (`QuarkusTransaction`).
- **RAG**: documentos en `documents/*.md`, ingesta propia + Gemini embeddings
  (`gemini-embedding-001`, 768 dims) en pgvector. El write agent NO usa RAG
  (`NoRetrievalAugmentorSupplier`).
- **Guardrails**: entrada en `RequestGuard` (caso de uso, mensaje crudo) → `422`;
  salida con `SecretRedactionGuardrail` sobre la respuesta del modelo.
- **Sin tests automáticos**: validación manual con la colección Postman en
  `agent-ai-quarkus/postman/`.

## Comandos habituales

```bash
# Clúster
kubectl --context kind-k8s-demos-cluster apply -f k8s/namespace.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/rbac -f k8s/mcp-read -f k8s/mcp-write

# Keycloak (ver keycloak/README.md)
kubectl --context kind-k8s-demos-cluster -n keycloak port-forward svc/keycloak 8090:8080

# Secretos (ver k8s/agent/*.example)
kubectl --context kind-k8s-demos-cluster -n mcp-system create secret generic gemini-api-key --from-literal=GEMINI_API_KEY=...
kubectl --context kind-k8s-demos-cluster -n mcp-system create secret generic neon-db --from-literal=DB_URL=... --from-literal=DB_USER=... --from-literal=DB_PASSWORD=...

# Agente: build native (solo Docker; ver Dockerfile) + kind
cd agent-ai-quarkus && mvn -DskipTests package -Dnative -Dquarkus.native.container-build=true
docker build -t agent-ai-quarkus:latest .
kind load docker-image agent-ai-quarkus:latest --name k8s-demos-cluster
kubectl --context kind-k8s-demos-cluster apply -f k8s/agent/deployment.yaml -f k8s/agent/service.yaml

# BFF (solo GCP): build native
cd agent-bff && mvn -DskipTests package -Dnative -Dquarkus.native.container-build=true
docker build -t agent-bff:latest .

# UI: build e imagen en kind
cd agent-ui && npm install && npm run build
docker build -t agent-ui:latest .
kind load docker-image agent-ui:latest --name k8s-demos-cluster

# Front + Gateway API (namespace front-apps)
kubectl --context kind-k8s-demos-cluster apply -f k8s/frontend/namespace.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/frontend/deployment.yaml -f k8s/frontend/service.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/gateway/gateway.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/gateway/referencegrant-agent.yaml -f k8s/gateway/referencegrant-keycloak.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/gateway/httproute-ui.yaml -f k8s/gateway/httproute-api.yaml -f k8s/gateway/httproute-keycloak.yaml

# Acceso único por Gateway (UI + /jconfperu + /realms en localhost:9090)
cd k8s/scripts && ./port-forward-all.sh

# Regenerar diagramas
npx @mermaid-js/mermaid-cli -i docs/diagrams/architecture.mmd -o docs/diagrams/architecture.png
```

## Definition of done (módulo)

1. `mvn -DskipTests package` compila y empaqueta.
2. Los endpoints `/query`, `/operate` y `/knowledge` responden `200` con
   `GenericResponseDto` y `data.agent` correcto.
3. Los errores (400/401/403/422/500) devuelven `ErrorResponseDto`.
4. Sin `traceparent` → `400`; los logs `[START] - REQUEST` y `[END] - RESPONSE`
   comparten `trace_id`.
5. La memoria persiste en `chat_memory_messages` y acumula turnos por `conversationId`.
6. `/knowledge` responde citando los documentos; guardrails de entrada → `422`.
7. La colección Postman pasa request por request (con `traceparent`).
