# agent-ai-quarkus

Microservicio Quarkus que expone un agente de IA (Gemini + MCP) para operar un
clúster Kubernetes con separación estricta de lectura y escritura.

## Qué es

- **Quarkus 3.40.x LTS · Java 21** · Clean Architecture (`domain`, `application`, `infrastructure`).
- Dos agentes LangChain4j (`@AiService`) conectados a dos servidores MCP distintos:
  - `ReadAgent` → `k8s-mcp-read` (solo lectura).
  - `WriteAgent` → `k8s-mcp-write` (escritura no destructiva).
- **Seguridad SmallRye JWT**: valida el token `Authorization: Bearer` emitido por
  Keycloak (realm `jconf`) contra su JWKS.
- **Trazabilidad W3C `traceparent`**: filtro que exige el header y registra
  `trace_id`/`span_id`/`parent_id` en el MDC.

## Estructura

| Paquete | Contenido |
|---|---|
| `domain/model` | `AgentMessage`, `AgentAnswer` |
| `domain/service` | puertos `ReadAgentPort`, `WriteAgentPort` |
| `domain/dto` | `GenericResponseDto`, `ErrorResponseDto`, DTOs de entrada/salida |
| `application` | `QueryAgentUseCase`, `OperateAgentUseCase`, `RequestContext` |
| `infrastructure/input/rest` | `AgentQueryResource`, `AgentOperateResource` |
| `infrastructure/ai` | `ReadAgent`, `WriteAgent` (`@AiService`) |
| `infrastructure/filter` | `Traceparent`, `TraceMdcKeys`, `RequestResponseLoggingFilter` |
| `infrastructure/exception` | mappers de validación, web, genérico y de seguridad |

## Endpoints

Root path: `/mitocode/api/v1/agent-ai-quarkus`.

| Método | Ruta | Roles | Descripción |
|---|---|---|---|
| `POST` | `/query` | developer, operator, sre | Consulta el clúster en modo lectura |
| `POST` | `/operate` | operator, sre | Operación de escritura; exige `confirm: true` |

Todos los endpoints requieren el header `traceparent` válido: sin él responden `400`.

## Configuración

| Variable | Por defecto | Uso |
|---|---|---|
| `GEMINI_API_KEY` | `replace-me` | API key de Gemini (Google AI) |
| `GEMINI_MODEL_ID` | `gemini-3.8-flash` | Modelo de chat |
| `MCP_READ_URL` | `http://localhost:9001/mcp` | MCP server de lectura |
| `MCP_WRITE_URL` | `http://localhost:9002/mcp` | MCP server de escritura |
| `JWT_PUBLIC_KEY_LOCATION` | JWKS interno de Keycloak | Punto de validación de firma |
| `JWT_ISSUER` | URL interna del realm `jconf` | Issuer esperado en el token |

> Los clientes MCP fijan `protocol-version=2025-11-25` porque el auto-detect del
> cliente intenta `2026-07-28` y `kubernetes-mcp-server` no lo soporta (`-32022`).

## Compilar y ejecutar

```bash
mvn package -DskipTests            # empaqueta el fat-jar (quarkus-app/)
mvn quarkus:dev                    # perfil dev (dev y servicios por port-forward)
```

## Validación manual

No hay tests automáticos. La validación se hace con la colección Postman en
`postman/` (entorno `agent-ai-quarkus-mitocode-env`): obtener tokens por rol en
Keycloak y probar `/query` y `/operate` con su matriz de errores (400/401/403).

> Desviación respecto al patrón del equipo: no se usa base de datos (Flyway ni
> Panache) ni el SDK OpenTelemetry. La trazabilidad es nativa sobre el header
> `traceparent` (MDC + logs), y el dominio no necesita persistencia.
