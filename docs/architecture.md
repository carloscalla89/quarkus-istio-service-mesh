# Diagrama de arquitectura de software

Vista de contexto y contenedores: una SPA React y Postman consumen un agente
Quarkus (Gemini) que opera el clúster a través de dos servidores MCP, recuerda las
conversaciones en PostgreSQL (Neon), responde con RAG, cachea respuestas y mantiene
un snapshot del clúster alimentado por MCP. Todo el tráfico del navegador entra por
un **Gateway API (Istio)**.

## Diagrama

```mermaid
%%{init: {"flowchart": {"wrappingWidth": 260, "htmlLabels": true}}}%%
flowchart TB
    Dev["Operador / Navegador"]
    GW["Gateway API (Istio)<br/>front-apps · :80<br/>/ · /jconfperu · /realms"]
    UI["agent-ui<br/>front-apps · React SPA"]
    KC["Keycloak 26<br/>keycloak · realm jconf"]
    Agent["agent-ai-quarkus<br/>mcp-system · guardrails<br/>/query · /operate · /knowledge"]
    Read["k8s-mcp-read<br/>mcp-system · read_only"]
    Write["k8s-mcp-write<br/>mcp-system · sin delete"]
    Gemini["Google Gemini<br/>LLM · embeddings"]
    Neon["Neon PostgreSQL<br/>pgvector · memoria · RAG"]
    API["Kubernetes API Server"]
    RBAC["RBAC<br/>mcp-view · mcp-editor"]

    Dev -->|"localhost:9090"| GW
    GW -->|"/ · SPA + login"| UI
    GW -->|"/jconfperu"| Agent
    GW -->|"/realms"| KC
    Agent -->|"API key"| Gemini
    Agent -->|"MCP · lectura"| Read
    Agent -->|"MCP · escritura"| Write
    Agent -->|"memoria · RAG"| Neon
    Read -->|"get / list / watch"| API
    Write -->|"create / update / patch"| API
    API -->|"autoriza con"| RBAC
    KC -.->|"JWKS"| Agent

    classDef entry fill:#F4F5FA,stroke:#8A93B2,stroke-width:1.5px,color:#0B0F28
    classDef front fill:#FDEBD3,stroke:#F89820,stroke-width:2px,color:#0B0F28
    classDef spa fill:#FFF4E4,stroke:#EFB25C,stroke-width:1.5px,color:#0B0F28
    classDef auth fill:#DEF6F0,stroke:#2BB39B,stroke-width:2px,color:#0B0F28
    classDef core fill:#FBE0E6,stroke:#DD0A37,stroke-width:2px,color:#0B0F28
    classDef write fill:#FDEBD3,stroke:#D97A0F,stroke-width:1.5px,color:#0B0F28
    classDef llm fill:#EDE7FB,stroke:#7C5CD6,stroke-width:1.5px,stroke-dasharray:5 4,color:#0B0F28
    classDef data fill:#E4F1FB,stroke:#2F7FB5,stroke-width:1.5px,color:#0B0F28
    classDef cluster fill:#E9EDF7,stroke:#5A6890,stroke-width:1.5px,color:#0B0F28

    class Dev entry
    class GW front
    class UI spa
    class KC auth
    class Agent core
    class Read auth
    class Write write
    class Gemini llm
    class Neon data
    class API,RBAC cluster

    linkStyle 5,8 stroke:#2BB39B,stroke-width:2px
    linkStyle 6,9 stroke:#D97A0F,stroke-width:2px
    linkStyle 11 stroke:#2BB39B,stroke-width:2px
```

## Routing del Gateway API

| Path | Backend | Namespace | Nota |
|---|---|---|---|
| `/jconfperu/*` | `agent-ai-quarkus:8080` | `mcp-system` | `ReferenceGrant` cross-namespace |
| `/realms/*` | `keycloak:8080` | `keycloak` | sin rewrite: Keycloak sirve en `/realms/...` |
| `/*` | `agent-ui:80` | `front-apps` | SPA (nginx estático) |

En kind el `svc/agent-gateway-istio` queda con `ExternalIP` `<pending>`; el acceso
es por port-forward (`k8s/scripts/port-forward-gateway.sh`, local `:9090`).

## Endpoints del agente

| Endpoint | Agente | Memoria | RAG | Caché | Tools MCP |
|---|---|---|---|---|---|
| `POST /query` | Read | sí | sí | sí (60s) | `k8s-mcp-read` + snapshot |
| `POST /operate` | Write | sí | no | no (invalida) | `k8s-mcp-write` |
| `POST /knowledge` | Knowledge | sí | sí | sí (60s) | — |

Todas las respuestas incluyen `data.cache` (`HIT`/`MISS`/`NONE`) y
`data.tokens` (`input`, `output`, `total`).

## Persistencia y caché (Neon PostgreSQL)

| Tabla | Qué guarda | Escritor |
|---|---|---|
| `chat_memory_messages` | memoria por `usuario:conversación` | `PanacheChatMemoryStore` |
| `kb_embeddings` | embeddings del corpus (pgvector, 768d) | ingestor propio al arrancar |
| `agent_response_cache` | respuesta + hash de (memoria + pregunta), TTL 60s | casos de uso |
| `cluster_snapshot` | pods y deployments (fase, ready, reinicios) | `ClusterSnapshotPoller` (MCP) |

### Caché de respuestas y tokens

1. Clave `sha256(memoryId + pregunta)`; **hit** → respuesta de la BD, **0 tokens**.
2. **Miss** → agente; se guarda la respuesta y se devuelven los tokens consumidos.
3. `operate` **invalida** el cache y **refresca el snapshot** de inmediato.
4. `TokenUsageListener` acumula tokens de todos los round-trips (tool-calling) y la
   UI muestra `↑input ↓output` por turno y el total de la sesión.

### Snapshot alimentado por MCP (guion)

El `ClusterSnapshotPoller` ejecuta las tools MCP (`pods_list`,
`resources_list`) cada 15s y escribe `cluster_snapshot`. El tool local
`clusterSnapshot()` del `ReadAgent` responde estados agregados desde la BD,
así que **las consultas repetidas de estado no repiten la llamada MCP**.

## Capas de defensa (5)

| # | Capa | Mecanismo |
|---|---|---|
| 0 | Guardrails de entrada | `RequestGuard`: prompt injection, tamaño, intención destructiva → **422** |
| 1 | JWT | roles en `realm_access.roles` → `@RolesAllowed` (developer no llega a `/operate`) |
| 2 | MCP server | `read_only=true` (read) · `disabled_tools=[delete, exec, run]` (write) |
| 3 | Agente | `@McpToolBox` separa tools por `@AiService`; RAG off en Write |
| 4 | RBAC clúster | `mcp-view` → `view` · `mcp-edit` → `mcp-editor` sin `delete` |

Además, un **guardrail de salida** (`SecretRedactionGuardrail`) redacta JWT,
claves y `password=...` en las respuestas del modelo.

## Protocolos

- **HTTP (navegador → Gateway)**: SPA y login same-origin; sin CORS.
- **REST + JWT**: `/jconfperu` → agente (root path `/jconfperu/api/v1/agent-ai-quarkus`).
- **OIDC**: la SPA obtiene el token en Keycloak vía `/realms`.
- **MCP sobre Streamable HTTP**: agente y poller ↔ servidores MCP (`/mcp`).
- **Kubernetes API**: cada MCP server usa su propia ServiceAccount.
- **Gemini**: chat (`gemini-3.8-flash`) y embeddings (`gemini-embedding-001`).
