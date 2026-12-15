# Arquitectura GCP (Cloud Run + GKE Standard (zonal))

El mismo sistema del repo, desplegado en Google Cloud como **híbrido**:

- **Cloud Run**: `front-ui` (nginx + proxy) y `agent-ai-quarkus` (native, min=0).
  Toda su configuración de despliegue vive en [`../gcp/cloudrun/`](../gcp/cloudrun/).
- **GKE Standard (zonal)**: `mcp-gateway` (Application LB **interno**, GKE Gateway
  API), los MCP servers (ClusterIP), Keycloak y los pods de demo.
- **Neon**: `conversational` (memoria/caché/RAG) y `keycloak-db`.
- **Secret Manager** y **Cloud Scheduler** como servicios de plataforma.

## Diagrama general

Vista para presentación, agrupada por plano de despliegue: **Cloud Run**,
**GKE Standard** y **servicios externos** (Neon y Gemini).

```mermaid
%%{init: {"flowchart": {"wrappingWidth": 240, "htmlLabels": true}}}%%
flowchart LR
    Browser["Navegador"]

    subgraph GCP["Google Cloud · proyecto"]
        subgraph CR["Cloud Run"]
            UI["front-ui<br/>nginx"]
            Agent["agent-ai-quarkus<br/>native"]
        end
        subgraph GKE["GKE Standard"]
            KC["Keycloak<br/>realm jconf"]
            GW["mcp-gateway<br/>interno · Gateway API"]
            MCP["k8s-mcp-read / write<br/>ClusterIP"]
            API["Kubernetes API"]
        end
    end

    subgraph EXT["Servicios externos (SaaS)"]
        Gemini["Google Gemini<br/>API externa"]
        Neon["Neon PostgreSQL<br/>serverless"]
    end

    Browser -->|"/"| UI
    UI -->|"/jconfperu"| Agent
    UI -->|"/realms"| KC
    Agent -->|"chat · embeddings"| Gemini
    Agent -->|"JWT del usuario"| GW
    Agent -->|"JDBC TLS"| Neon
    GW -->|"/mcp read · write"| MCP
    MCP -->|"ServiceAccount"| API

    classDef entry fill:#F4F5FA,stroke:#8A93B2,stroke-width:1.5px,color:#0B0F28
    classDef front fill:#FDEBD3,stroke:#F89820,stroke-width:2px,color:#0B0F28
    classDef core fill:#FBE0E6,stroke:#DD0A37,stroke-width:2px,color:#0B0F28
    classDef auth fill:#DEF6F0,stroke:#2BB39B,stroke-width:2px,color:#0B0F28
    classDef data fill:#E4F1FB,stroke:#2F7FB5,stroke-width:1.5px,color:#0B0F28
    classDef llm fill:#EDE7FB,stroke:#7C5CD6,stroke-width:1.5px,stroke-dasharray:5 4,color:#0B0F28
    classDef edge fill:#FDEBD3,stroke:#D97A0F,stroke-width:2px,color:#0B0F28
    classDef cluster fill:#E9EDF7,stroke:#5A6890,stroke-width:1.5px,color:#0B0F28

    class Browser entry
    class UI front
    class Agent core
    class KC auth
    class Gemini llm
    class GW edge
    class Neon data
    class MCP data
    class API cluster

    style GCP fill:#FAFBFE,stroke:#8A93B2,stroke-width:1.5px,color:#0B0F28
    style CR fill:#FFF6EA,stroke:#F89820,stroke-width:1.5px,color:#0B0F28
    style GKE fill:#EAF6FB,stroke:#2F7FB5,stroke-width:1.5px,color:#0B0F28
    style EXT fill:#F4F5FA,stroke:#8A93B2,stroke-width:1.5px,stroke-dasharray:5 4,color:#0B0F28

    linkStyle 6 stroke:#D97A0F,stroke-width:2px
    linkStyle 7 stroke:#D97A0F,stroke-width:2px
```

## Diagrama detallado

Todos los componentes del despliegue: mcp-gateway interno, MCP separados, RBAC,
Neon x2, Scheduler y Secret Manager.

```mermaid
%%{init: {"flowchart": {"wrappingWidth": 240, "htmlLabels": true}}}%%
flowchart TB
    Browser["Navegador"]
    UI["front-ui<br/>Cloud Run · nginx"]
    Agent["agent-ai-quarkus<br/>Cloud Run · native<br/>/query · /operate · /knowledge"]
    KC["Keycloak<br/>GKE · realm jconf<br/>+ Neon keycloak-db"]
    SM["Secret Manager"]
    Gemini["Google Gemini<br/>chat · embeddings"]
    GW["mcp-gateway<br/>GKE · LB interno"]
    NeonC["Neon conversational<br/>memoria · caché · pgvector"]
    Sched["Cloud Scheduler<br/>cada 1 min"]
    Read["k8s-mcp-read<br/>ClusterIP · read_only"]
    Write["k8s-mcp-write<br/>ClusterIP · sin delete"]
    API["Kubernetes API"]
    RBAC["RBAC<br/>mcp-view · mcp-edit"]

    Browser -->|"/"| UI
    UI -->|"/jconfperu"| Agent
    UI -->|"/realms"| KC
    Agent -->|"secretos"| SM
    Agent -->|"chat · embeddings"| Gemini
    Agent -->|"JWT del usuario"| GW
    Agent -->|"JDBC TLS"| NeonC
    Agent -->|"endpoint snapshot · 1 min"| Sched
    GW -->|"/mcp/read"| Read
    GW -->|"/mcp/write"| Write
    Read -->|"SA mcp-view"| API
    Write -->|"SA mcp-edit"| API
    API -->|"autoriza"| RBAC

    classDef entry fill:#F4F5FA,stroke:#8A93B2,stroke-width:1.5px,color:#0B0F28
    classDef front fill:#FDEBD3,stroke:#F89820,stroke-width:2px,color:#0B0F28
    classDef core fill:#FBE0E6,stroke:#DD0A37,stroke-width:2px,color:#0B0F28
    classDef auth fill:#DEF6F0,stroke:#2BB39B,stroke-width:2px,color:#0B0F28
    classDef data fill:#E4F1FB,stroke:#2F7FB5,stroke-width:1.5px,color:#0B0F28
    classDef llm fill:#EDE7FB,stroke:#7C5CD6,stroke-width:1.5px,stroke-dasharray:5 4,color:#0B0F28
    classDef edge fill:#FDEBD3,stroke:#D97A0F,stroke-width:2px,color:#0B0F28
    classDef platform fill:#F4F5FA,stroke:#8A93B2,stroke-width:1.5px,stroke-dasharray:4 3,color:#0B0F28
    classDef cluster fill:#E9EDF7,stroke:#5A6890,stroke-width:1.5px,color:#0B0F28

    class Browser entry
    class UI front
    class Agent core
    class KC auth
    class Gemini llm
    class GW edge
    class NeonC data
    class Read,Write data
    class SM,Sched platform
    class API,RBAC cluster

    linkStyle 8,10 stroke:#2BB39B,stroke-width:2px
    linkStyle 9,11 stroke:#D97A0F,stroke-width:2px
```

## Flujo de una consulta

1. Navegador → Cloud Run UI (`/` estáticos; `/realms` proxy a Keycloak;
   `/jconfperu` proxy al agente). **Same-origin**, sin CORS.
2. El usuario hace login (password grant) contra Keycloak vía el proxy.
3. La SPA llama `/query` con su JWT; el agente (Cloud Run) lo valida con el JWKS
   público de Keycloak y compone `memoryId = usuario:conversación`.
4. El agente llama al **mcp-gateway** (`/mcp/read`) con el JWT del usuario, a
   través de la IP interna del LB regional (Cloud Run sale por Direct VPC egress).
   El gateway enruta a `k8s-mcp-read`; el pod MCP no tiene IP pública ni auth
   propia.
5. El MCP ejecuta con su ServiceAccount (`cluster_auth_mode=kubeconfig`). El API
   server aplica RBAC. El server MCP **no** activa `require_oauth`: esa
   combinación con `kubeconfig` está prohibida por el propio server (exigiría
   passthrough o token exchange).
6. La respuesta vuelve; el agente cachea (60s), guarda memoria y devuelve tokens.
7. Cloud Scheduler refresca el snapshot cada minuto; el snapshot lo lee el
   agente desde Neon para estados agregados.

## Capas de seguridad en GCP

| Capa | Mecanismo |
|---|---|
| 0 | Guardrails de entrada (422) |
| 1 | Keycloak JWT → `@RolesAllowed` en el agente |
| 2 | `mcp-gateway` interno (LB regional sin IP pública: solo alcanzable desde la VPC) |
| 3 | `@McpToolBox` (read/write separados) |
| 4 | RBAC de GKE (SA `mcp-view` / `mcp-edit`) |
| 5 | (passthrough opcional) identidad de usuario en el API server |

> En GCP **no** hay validación JWT en el borde ni allowlist por tool: eso vivía en
> el `agent-bff`, que se retiró. La separación efectiva queda en el agente
> (`@McpToolBox`), en `read_only`/`disabled_tools` de cada MCP y en el RBAC.

## Diferencias con kind

| Tema | kind | GCP |
|---|---|---|
| Agente | Deployment en el cluster | Cloud Run native (min=0) |
| MCP gateway | `mcp-gateway` (Istio): JWT + roles por path | `mcp-gateway` (GKE Gateway API, LB interno): sin JWT en el borde |
| 401/403 del borde | Envoy (`EnvoyFilter`): JSON con forma de `ErrorResponseDto` y mensaje genérico | App (`@RolesAllowed` + mappers): `ErrorResponseDto` |
| MCP | Sin auth en el pod; solo el gateway llega (NetworkPolicy) | Sin auth en el pod; solo desde la VPC (LB interno) |
| Keycloak | PVC local | Deployment + Neon `keycloak-db` |
| Front | Sin front en el clúster: `front-ui` en Cloud Run (dev local con vite) | Cloud Run `front-ui` (nginx + proxy same-origin); config en `gcp/cloudrun/` |
| Snapshot | `@Scheduled` en el pod | Scheduler → endpoint interno |
| Secretos | k8s Secrets | Secret Manager |
