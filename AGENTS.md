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
| `k8s-ui/` | SPA React + Vite (frontend de la demo) | Sin librerías de UI; routing lo hace el Gateway API |
| `k8s/` | Manifiestos del clúster (`front-apps`, `experience-interface`, `mcp-system`, RBAC, MCP servers, `front-gateway`, `mcp-gateway`, `mesh`, NetworkPolicy, demo) | Un recurso por archivo |
| `keycloak/` | Realm `jconf` (JSON de preconfiguración) | Reutilizar el Keycloak existente (namespace `keycloak`); no crear otro |
| `docs/` | Diagramas Mermaid (inline en los `.md`) + Markdown | Mantener al día al cambiar la arquitectura |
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
  **Excepción (PoC de kind)**: en `experience-interface` y `mcp-system` la
  authN/authZ vive en la malla (sidecars de Istio). El agente no valida la firma:
  consume `x-jwt-payload` que publica el `RequestAuthentication`, y los roles los
  exige la `AuthorizationPolicy` del pod. Ver `k8s/mesh/README.md`.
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
# Clúster (namespaces: mcp-system, experience-interface, front-apps)
kubectl --context kind-k8s-demos-cluster apply -f k8s/namespace.yaml -f k8s/experience-interface/namespace.yaml -f k8s/frontend/namespace.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/rbac -f k8s/mcp-read -f k8s/mcp-write

# Keycloak (ver keycloak/README.md)
kubectl --context kind-k8s-demos-cluster -n keycloak port-forward svc/keycloak 8090:8080

# Secretos (ver k8s/experience-interface/*.example)
kubectl --context kind-k8s-demos-cluster -n experience-interface create secret generic gemini-api-key --from-literal=GEMINI_API_KEY=...
kubectl --context kind-k8s-demos-cluster -n experience-interface create secret generic neon-db --from-literal=DB_URL=... --from-literal=DB_USER=... --from-literal=DB_PASSWORD=...
kubectl --context kind-k8s-demos-cluster -n experience-interface create secret generic keycloak-service-client --from-literal=CLIENT_SECRET=...

# Gateways: routing MCP + routing de la UI
kubectl --context kind-k8s-demos-cluster apply -f k8s/mcp-gateway -f k8s/front-gateway

# Mesh: sidecars (2/2) en ambos namespaces + políticas Istio + STRICT global
k8s/scripts/enable-mesh-mcp.sh
kubectl --context kind-k8s-demos-cluster apply -R -f k8s/mesh

# Aislamiento de red (default deny + allowlist) al final
kubectl --context kind-k8s-demos-cluster apply -f k8s/networkpolicy

# Agente: build native (solo Docker; ver Dockerfile) + kind
cd agent-ai-quarkus && mvn -DskipTests package -Dnative -Dquarkus.native.container-build=true
docker build -t agent-ai-quarkus:latest .
kind load docker-image agent-ai-quarkus:latest --name k8s-demos-cluster
kubectl --context kind-k8s-demos-cluster apply -f k8s/experience-interface/

# UI: build e imagen en kind
cd k8s-ui && npm install && npm run build
docker build -t k8s-ui:latest .
kind load docker-image k8s-ui:latest --name k8s-demos-cluster

# Front + Gateway API (namespace front-apps)
kubectl --context kind-k8s-demos-cluster apply -f k8s/frontend/namespace.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/frontend/deployment.yaml -f k8s/frontend/service.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/front-gateway/gateway.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/front-gateway/referencegrant-agent.yaml -f k8s/front-gateway/referencegrant-keycloak.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/front-gateway/httproute-ui.yaml -f k8s/front-gateway/httproute-api.yaml -f k8s/front-gateway/httproute-keycloak.yaml

# Acceso único por Gateway (UI + /jconfperu + /realms en localhost:9090)
cd k8s/scripts && ./port-forward-gateway.sh
./port-forward-keycloak.sh
# MCP gateway en localhost:9091 (único camino a los MCP servers)
./port-forward-mcp-gateway.sh
```

Los diagramas Mermaid viven **inline** en `docs/architecture.md`,
`docs/components.md` y `docs/gcp-architecture.md` (no hay carpeta `docs/diagrams`).

## Definition of done (módulo)

1. `mvn -DskipTests package` compila y empaqueta.
2. Los endpoints `/query`, `/operate` y `/knowledge` responden `200` con
   `GenericResponseDto` y `data.agent` correcto.
3. Los errores del **contrato de la app** (400/422/500 y los 401/403 que origine el
   microservicio) devuelven `ErrorResponseDto`. Con la malla activa, el `401/403`
   de autenticación lo produce Envoy con el mismo JSON y un mensaje genérico
   (`k8s/mesh/*/envoyfilter-json-errors-*.yaml`); el detalle de la política solo
   está en el access log del `istio-proxy`.
4. Sin `traceparent` → `400`; los logs `[START] - REQUEST` y `[END] - RESPONSE`
   comparten `trace_id`.
5. La memoria persiste en `chat_memory_messages` y acumula turnos por `conversationId`.
6. `/knowledge` responde citando los documentos; guardrails de entrada → `422`.
7. La colección Postman pasa request por request (con `traceparent`).
8. `/mcp/read` y `/mcp/write` solo son alcanzables a través del `mcp-gateway`
   (sin token → `403`; `developer` en `/mcp/write` → `403`).
9. El poller refresca `cluster_snapshot` usando el service token
   (`client_credentials`) del cliente `agent-service`.
10. `experience-interface` y `mcp-system` corren con sidecar (`2/2`, agente y MCP):
    texto plano entre pods → `connection reset` (STRICT global) y otra identidad →
    denegado.
11. El agente **no** valida el JWT: token inválido → `401` de Envoy y la petición
    no aparece en los logs de la app (`[START] - REQUEST`).
12. Aislamiento: **default deny** en ambos namespaces; solo se permite
    `front-gateway`→agente, agente→`mcp-gateway` y `mcp-gateway`→MCP servers.
