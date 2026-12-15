# agent-ai-quarkus

Microservicio Quarkus que expone un agente de IA (Gemini + MCP) para operar un
clúster Kubernetes con separación estricta de lectura/escritura, memoria
persistente, RAG y guardrails.

## Qué es

- **Quarkus 3.40.x LTS · Java 21** · Clean Architecture (`domain`, `application`, `infrastructure`).
- Tres agentes LangChain4j (`@AiService`):
  - `ReadAgent` → `k8s-mcp-read` (solo lectura) + RAG.
  - `WriteAgent` → `k8s-mcp-write` (escritura no destructiva), sin RAG.
  - `KnowledgeAgent` → RAG puro sobre los documentos de Kubernetes.
- **Memoria persistente** en PostgreSQL (Neon) con Panache + Flyway:
  `memoryId = <usuario JWT>:<conversationId>`.
- **RAG**: El ingestor propio ingesta `documents/*.md` al arrancar; embeddings de
  `gemini-embedding-001` (768 dims) en **pgvector**.
- **Guardrails**: entrada (`RequestGuard`: prompt injection, tamaño, intención
  destructiva → `422`) y salida (`SecretRedactionGuardrail`).
- **Seguridad delegada a la malla** (PoC kind): el JWT lo valida el sidecar de
  Istio (`RequestAuthentication` + `outputPayloadToHeader: x-jwt-payload`) y los
  roles los exige su `AuthorizationPolicy`; la app solo decodifica la identidad.
  SmallRye JWT queda deshabilitado. **Trazabilidad W3C** propia.

## Estructura

| Paquete | Contenido |
|---|---|
| `domain/model` | `AgentMessage`, `AgentAnswer` |
| `domain/service` | puertos `ReadAgentPort`, `WriteAgentPort`, `KnowledgePort` |
| `domain/dto` | `GenericResponseDto`, `ErrorResponseDto`, DTOs con `conversationId` |
| `application` | use cases, `MemoryIdResolver`, `RequestContext` |
| `application/guardrail` | `RequestGuard`, `GuardrailViolationException` |
| `infrastructure/input/rest` | `AgentQueryResource`, `AgentOperateResource`, `AgentKnowledgeResource` |
| `infrastructure/ai` | `ReadAgent`, `WriteAgent`, `KnowledgeAgent`, `PostgresChatMemoryProvider`, `guardrail/SecretRedactionGuardrail` |
| `infrastructure/output/persistence` | entity + repositorio + `PanacheChatMemoryStore` |
| `infrastructure/filter` | `Traceparent`, `TraceMdcKeys`, `RequestResponseLoggingFilter` |
| `infrastructure/security` | `MeshIdentityParser` (decodifica `x-jwt-payload`; la firma la valida el sidecar) |
| `infrastructure/exception` | mappers 400/401/403/422/500 |
| `src/main/resources/documents` | 8 documentos de fundamentos de Kubernetes (corpus RAG) |
| `src/main/resources/db/migration` | Flyway `V1__chat_memory.sql` |

## Endpoints

Root path: `/jconfperu/api/v1/agent-ai-quarkus`.

| Método | Ruta | Roles | Descripción |
|---|---|---|---|
| `POST` | `/query` | developer, operator, sre | Consulta el clúster en modo lectura |
| `POST` | `/operate` | operator, sre | Operación de escritura; exige `confirm: true` |
| `POST` | `/knowledge` | developer, operator, sre | Preguntas sobre fundamentos de Kubernetes (RAG) |

Todos requieren `traceparent`: sin él → `400`. Los guardrails de entrada → `422`.

## Configuración

| Variable | Por defecto | Uso |
|---|---|---|
| `GEMINI_API_KEY` | `replace-me` | API key de Gemini (chat + embeddings) |
| `GEMINI_MODEL_ID` | `gemini-3.8-flash` | Modelo de chat |
| `GEMINI_EMBEDDING_MODEL_ID` | `gemini-embedding-001` | Modelo de embeddings (768 dims) |
| `MCP_READ_URL` | `http://localhost:9001/mcp` | MCP de lectura (en clúster: `http://mcp-gateway-istio.mcp-system.svc.cluster.local:8080/mcp/read`) |
| `MCP_WRITE_URL` | `http://localhost:9002/mcp` | MCP de escritura (en clúster: `…:8080/mcp/write`) |
| `KEYCLOAK_TOKEN_URL` | vacío | endpoint de token para `client_credentials` (poller) |
| `KEYCLOAK_CLIENT_ID` | vacío | cliente confidencial (`agent-service`) |
| `KEYCLOAK_CLIENT_SECRET` | vacío | secret del cliente (k8s Secret `keycloak-service-client`) |
| `JWT_PUBLIC_KEY_LOCATION` | JWKS interno de Keycloak | inerte mientras la app no valide (la usa el sidecar) |
| `JWT_ISSUER` | URL interna del realm `jconf` | inerte mientras la app no valide (la usa el sidecar) |
| `app.security.require-mesh-identity` | `true` (dev: `false`) | exige `x-jwt-payload` en rutas de negocio → 401 |
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | — (obligatorias en prod) | Neon PostgreSQL |
| `app.chat-memory.window-size` | `10` | mensajes por conversación |
| `app.response-cache.ttl-seconds` | `60` | TTL del cache de respuestas |
| `app.snapshot.refresh-interval` | `15s` | refresco del snapshot (MCP → BD) |
| `app.snapshot.namespaces` | `apps,mcp-system,experience-interface,keycloak,default` | namespaces incluidos |

> Los clientes MCP fijan `protocol-version=2025-11-25` (`kubernetes-mcp-server`
> no soporta `2026-07-28`).

## Memoria y RAG (detalles)

- Los `@AiService` son **`@ApplicationScoped`**: con el scope por defecto
  (request) LangChain4j borra la memoria al terminar cada petición.
- `PanacheChatMemoryStore` usa `QuarkusTransaction.requiringNew()` porque el store
  se invoca al cerrar la invocación, fuera del ciclo transaccional del request.
- La ingesta es idempotente: si `kb_embeddings` ya tiene filas, se salta (sin re-embeddings en cada cold start).
- El texto que se persiste en memoria es el mensaje **aumentado** con RAG; por eso
  los guardrails de entrada se aplican en el caso de uso (mensaje crudo), no como
  `@InputGuardrails` de la extensión.

## Caché, snapshot y tokens

- **Caché** (`agent_response_cache`): clave `sha256(memoryId + pregunta)`; TTL 60s.
  Hit → respuesta de la BD con `cache=HIT` y **0 tokens**. `/operate` invalida.
- **Snapshot** (`cluster_snapshot`): `ClusterSnapshotPoller` (`@Scheduled` 15s) usa los
  `McpClient` (`pods_list`, `resources_list`) y escribe el read-model. El tool local
  `clusterSnapshot()` del `ReadAgent` responde estados desde la BD.
- **Tokens**: `TokenUsageListener` acumula los round-trips del tool-calling en el
  `TokenUsageRecorder` (`@RequestScoped`); la respuesta incluye `data.tokens`.
- Migraciones: `V1__chat_memory.sql` y `V2__cache_and_snapshot.sql`.

## Native (obligatorio en las imágenes)

- Build: `mvn -DskipTests clean package -Pnative` (perfil `native` con
  `quarkus.native.container-build=true`; requiere Docker).
- La imagen Docker copia `target/*-runner` (ver `Dockerfile`).
- **Trampas ya corregidas** (no re-introducir):
  - `HttpClient`/`SecureRandom` en campos **static** → fallo "object in the
    image heap". Deben crearse en runtime (instancia) o usar `ThreadLocalRandom`.
  - `@ConfigProperty(defaultValue = "")` en `String` falla en native → usar
    `Optional<String>`.
  - Los DTOs de Gemini (chat/embeddings) necesitan reflexión:
    `NativeReflectionConfig` con `classNames` (varias clases son package-private).
- `quarkus.native.resources.includes=documents/*` embebe el corpus RAG.
- La ingesta es idempotente (`kb_embeddings` con filas → se salta).

## Compilar y ejecutar

```bash
# Secretos locales (opcion C): copia la plantilla y rellena lo que necesites.
# config/local.properties esta en .gitignore y se carga con quarkus.config.locations.
mkdir -p config && cp local.properties.example config/local.properties

mvn package -DskipTests            # empaqueta el fat-jar (quarkus-app/)
mvn quarkus:dev                    # perfil dev (Dev Services levanta PostgreSQL con pgvector)
```

> Nunca pongas valores reales en `application.properties`: usa `${VAR}` y deja el
> valor en `config/local.properties` (dev) o en variables de entorno / Secrets
> (clúster y nube).

## Validación manual

No hay tests automáticos. Se valida con la colección Postman en `postman/`
(entorno `agent-ai-quarkus-jconfperu-env`) y con la UI (`front-ui`, Cloud Run): memoria
(turnos con el mismo `conversationId`), RAG (`/knowledge`) y guardrails (422).

- `postman/agent-direct.*` → **nivel 1**: agente directo por `:8080` (sin UI).
- `postman/agent-ai-quarkus.*` → colección completa de la demo.

> Desviación respecto al patrón del equipo: no se usa el SDK OpenTelemetry; la
> trazabilidad es nativa sobre `traceparent` (MDC + logs).
