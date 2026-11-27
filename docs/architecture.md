# Diagrama de arquitectura de software

Vista de contexto y contenedores: una SPA React y Postman entran por un
**Gateway API (Istio)** que reparte por prefijo; el agente Quarkus (Gemini)
opera el clúster a través de dos servidores MCP, con separación estricta de
lectura y escritura en **cuatro capas de defensa**.

## Diagrama

```mermaid
%%{init: {"flowchart": {"wrappingWidth": 260, "htmlLabels": true}}}%%
flowchart TB
    Dev["Operador / Navegador"]
    GW["Gateway API (Istio)<br/>front-apps · :80<br/>/ · /mitocode · /realms"]
    UI["agent-ui<br/>front-apps · React SPA"]
    KC["Keycloak 26<br/>keycloak · realm jconf"]
    Agent["agent-ai-quarkus<br/>mcp-system<br/>Quarkus 3.40 · LangChain4j"]
    Read["k8s-mcp-read<br/>mcp-system · read_only"]
    Write["k8s-mcp-write<br/>mcp-system · sin delete"]
    Gemini["Google Gemini<br/>gemini-3.8-flash"]
    API["Kubernetes API Server"]
    RBAC["RBAC<br/>mcp-view · mcp-editor"]

    Dev -->|"localhost:9090"| GW
    GW -->|"/ · SPA + login"| UI
    GW -->|"/mitocode"| Agent
    GW -->|"/realms"| KC
    Agent -->|"MCP · lectura"| Read
    Agent -->|"HTTPS · API key"| Gemini
    Agent -->|"MCP · escritura"| Write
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
    classDef cluster fill:#E9EDF7,stroke:#5A6890,stroke-width:1.5px,color:#0B0F28

    class Dev entry
    class GW front
    class UI spa
    class KC auth
    class Agent core
    class Read auth
    class Write write
    class Gemini llm
    class API,RBAC cluster

    linkStyle 4,7 stroke:#2BB39B,stroke-width:2px
    linkStyle 6,8 stroke:#D97A0F,stroke-width:2px
    linkStyle 10 stroke:#2BB39B,stroke-width:2px
```

El diagrama se lee de arriba abajo en un eje central: **entrada → gateway →
agente → dependencias → API → RBAC**, con pares simétricos a los lados (SPA
frente a Keycloak; lectura frente a escritura) y el modelo en el centro del
abanico del agente. El namespace de cada componente va en su etiqueta
(`front-apps`, `mcp-system`, `keycloak`) para no romper la simetría con cajas
de clúster que desplazan las ramas.

## Routing del Gateway API

Un único punto de entrada HTTP; el `Gateway` vive en `front-apps` y los
`HTTPRoute` reparten por prefijo (el catch-all pierde ante las rutas específicas):

| Path | Backend | Namespace | Nota |
|---|---|---|---|
| `/mitocode/*` | `agent-ai-quarkus:8080` | `mcp-system` | `ReferenceGrant` cross-namespace |
| `/realms/*` | `keycloak:8080` | `keycloak` | sin rewrite: Keycloak sirve en `/realms/...` |
| `/*` | `agent-ui:80` | `front-apps` | SPA (nginx estático) |

En kind no hay LoadBalancer: el `svc/agent-gateway-istio` queda con `ExternalIP`
`<pending>` y el acceso es por port-forward (`k8s/scripts/port-forward-gateway.sh`,
local `:9090`).

## Capas de defensa (separación read/write)

| # | Capa | Mecanismo |
|---|---|---|
| 1 | JWT | Roles en `realm_access.roles` → `@RolesAllowed` (developer no llega a `/operate`) |
| 2 | MCP server | `read_only=true` (read) · `disabled_tools=[delete, exec, run]` (write) |
| 3 | Agente | `@McpToolBox` separa las tools por `@AiService` (`ReadAgent` / `WriteAgent`) |
| 4 | RBAC clúster | `mcp-view` → `view` · `mcp-edit` → `mcp-editor` sin `delete` |

## Protocolos

- **HTTP (navegador → Gateway)**: SPA y login same-origin; sin CORS.
- **REST + JWT**: `/mitocode` → agente (root path `/mitocode/api/v1/agent-ai-quarkus`).
- **OIDC**: la SPA obtiene el token en Keycloak (password grant, demo) vía `/realms`.
- **MCP sobre Streamable HTTP**: agente ↔ servidores MCP (`/mcp`).
- **Kubernetes API**: cada MCP server usa su propìa ServiceAccount.
- **Gemini**: llamada HTTPS del agente al modelo (`gemini-3.8-flash`).
