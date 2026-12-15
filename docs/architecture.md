# Diagrama de arquitectura de software

Vista de contexto y contenedores: una SPA React (`front-ui`, desplegada en **Cloud
Run** con nginx como proxy same-origin) y Postman consumen un agente Quarkus (Gemini)
que opera el clúster a través de dos servidores MCP, recuerda las conversaciones en
PostgreSQL (Neon), responde con RAG, cachea respuestas y mantiene un snapshot del
clúster alimentado por MCP. En kind el borde del demo es un **Gateway API (Istio)**,
`infra-gateway` en el namespace `istio-ingress-infra`, que expone el agente
(`/jconfperu`) y Keycloak (`/realms`); el tráfico MCP pasa por un segundo gateway
dedicado (`mcp-gateway`, `mcp-system`) que valida el JWT y el rol por ruta. Los
workloads de `experience-interface` y `mcp-system` corren con **sidecar (malla)**: la
autenticación del JWT y los roles por ruta se resuelven en infraestructura, y los
rechazos `401/403` salen como `ErrorResponseDto` con mensaje genérico. Todo el
este-oeste entre namespaces está en **default deny** (NetworkPolicy + AP).

## Diagrama

```mermaid
%%{init: {"flowchart": {"wrappingWidth": 260, "htmlLabels": true}}}%%
flowchart TB
    Dev["Operador / Navegador / Postman"]

    subgraph CR["Cloud Run · front"]
        UI["front-ui<br/>React SPA + nginx<br/>proxy same-origin"]
    end

    subgraph IG["istio-ingress-infra"]
        GW["infra-gateway (Istio)<br/>:80 · /jconfperu · /realms"]
    end

    subgraph EI["experience-interface · sidecar 2/2"]
        Agent["agent-ai-quarkus + sidecar<br/>/query · /operate · /knowledge"]
    end

    subgraph MS["mcp-system · sidecars 2/2 · mTLS STRICT"]
        MCPGW["mcp-gateway (Istio)<br/>:8080 · JWT + roles por path"]
        Read["k8s-mcp-read + sidecar<br/>read_only"]
        Write["k8s-mcp-write + sidecar<br/>sin delete"]
    end

    KC["Keycloak 26<br/>keycloak · realm jconf"]
    Gemini["Google Gemini<br/>LLM · embeddings"]
    Neon["Neon PostgreSQL<br/>pgvector · memoria · RAG"]
    API["Kubernetes API Server"]
    RBAC["RBAC<br/>mcp-view · mcp-editor"]

    Dev -->|"https://front-ui…run.app"| UI
    UI -->|"/jconfperu"| GW
    UI -->|"/realms"| KC
    Dev -.->|":9090 · port-forward / Postman"| GW
    GW -->|"/jconfperu"| Agent
    GW -->|"/realms"| KC
    Agent -->|"API key"| Gemini
    Agent -->|"MCP · JWT del usuario<br/>o service token"| MCPGW
    MCPGW -->|"mTLS · /mcp/read"| Read
    MCPGW -->|"mTLS · /mcp/write"| Write
    Agent -->|"memoria · RAG"| Neon
    Read -->|"get / list / watch"| API
    Write -->|"create / update / patch"| API
    API -->|"autoriza con"| RBAC
    KC -.->|"JWKS"| Agent
    KC -.->|"JWKS · roles"| MCPGW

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
    class GW,MCPGW front
    class UI spa
    class KC auth
    class Agent core
    class Read auth
    class Write write
    class Gemini llm
    class Neon data
    class API,RBAC cluster

    style CR fill:#FFF6EA,stroke:#F89820,stroke-width:1.5px,color:#0B0F28
    style IG fill:#F4F5FA,stroke:#8A93B2,stroke-width:1.5px,color:#0B0F28
    style EI fill:#FBE0E6,stroke:#DD0A37,stroke-width:1.5px,color:#0B0F28
    style MS fill:#EAF6FB,stroke:#2F7FB5,stroke-width:1.5px,color:#0B0F28
```

Notas de la vista:

- **Front fuera del clúster**: `front-ui` se despliega en **Cloud Run**
  (`gcp/cloudrun/`): nginx sirve la SPA y hace proxy same-origin de `/jconfperu` al
  agente (`AGENT_URL`) y de `/realms` a Keycloak (`KEYCLOAK_URL`). En kind no hay
  frontend; el borde es `infra-gateway` (`istio-ingress-infra`).
- **JWT en la malla**: el `infra-gateway` solo enruta; la validación de firma/`iss` y
  los roles por path la hacen el sidecar del agente (`RequestAuthentication` +
  `AuthorizationPolicy`) y el `mcp-gateway` (borde del plano MCP).
- **401/403**: los produce Envoy (no la app) y salen con el mismo JSON que el
  `ErrorResponseDto` y un mensaje genérico (`k8s/mesh/*/envoyfilter-json-errors-*.yaml`).
  El detalle de qué política negó queda en el access log del `istio-proxy`.
- **NetworkPolicy**: solo los pods del `mcp-gateway` alcanzan los MCP (9001/9002);
  el agente nunca habla directo con ellos.
- **Poller sin usuario**: `ClusterSnapshotPoller` usa `client_credentials`
  (`agent-service`, rol `developer`) para llamar a `/mcp/read` cada 15 s.

## Despliegue en Kubernetes (kind)

Vista de despliegue: namespaces, workloads, gateways y las capas transversales
(sidecars, mTLS, `NetworkPolicy`, `EnvoyFilter`) del clúster local.

```mermaid
%%{init: {"flowchart": {"wrappingWidth": 230, "htmlLabels": true}}}%%
flowchart LR
    Browser["Operador / navegador"]

    subgraph CLUSTER["kind · k8s-demos-cluster · Istio service mesh · PeerAuthentication STRICT · EnvoyFilter 401/403 JSON"]
        direction LR
        subgraph NIG["istio-ingress-infra"]
            direction TB
            AGW["infra-gateway-istio<br/>Envoy Gateway API · :80"]
            POL_IG["Gateway infra-gateway<br/>routing norte-sur (/jconfperu · /realms)"]
        end
        subgraph NEI["experience-interface"]
            direction TB
            AGT["agent-ai-quarkus<br/>2/2 · app + istio-proxy"]
            POL_EI["RequestAuthentication<br/>AuthorizationPolicy<br/>NetworkPolicy"]
        end
        subgraph NSM["mcp-system"]
            direction TB
            MGW["mcp-gateway-istio<br/>Envoy · :8080"]
            SREAD["k8s-mcp-read<br/>2/2 · read_only"]
            SWRITE["k8s-mcp-write<br/>2/2 · sin delete"]
            POL_MS["RequestAuthentication<br/>AuthorizationPolicy<br/>NetworkPolicy"]
        end
        subgraph NKEY["keycloak"]
            direction TB
            KC["keycloak<br/>:8080 · realm jconf"]
            POL_KC["fuera de la malla<br/>JWKS · /realms"]
        end
    end

    Browser -->|":9090 port-forward (dev / Postman)"| AGW
    AGW -->|"/jconfperu · mTLS"| AGT
    AGW -->|"/realms"| KC
    AGT -->|"Bearer JWT"| MGW
    MGW -->|"mTLS"| SREAD
    MGW -->|"mTLS"| SWRITE

    classDef entry fill:#F4F5FA,stroke:#8A93B2,stroke-width:1.5px,color:#0B0F28
    classDef front fill:#FDEBD3,stroke:#F89820,stroke-width:2px,color:#0B0F28
    classDef core fill:#FBE0E6,stroke:#DD0A37,stroke-width:2px,color:#0B0F28
    classDef auth fill:#DEF6F0,stroke:#2BB39B,stroke-width:2px,color:#0B0F28
    classDef data fill:#E4F1FB,stroke:#2F7FB5,stroke-width:1.5px,color:#0B0F28
    classDef pol fill:#F3F0FA,stroke:#7C5CD6,stroke-width:1.5px,stroke-dasharray:4 3,color:#0B0F28

    class Browser entry
    class AGW,MGW front
    class AGT core
    class KC auth
    class SREAD,SWRITE data
    class POL_IG,POL_EI,POL_MS,POL_KC pol

    style CLUSTER fill:#EAF6FB,stroke:#2F7FB5,stroke-width:1.5px,color:#0B0F28
    style NIG fill:#F4F5FA,stroke:#8A93B2,stroke-width:1.5px,color:#0B0F28
    style NEI fill:#FBE0E6,stroke:#DD0A37,stroke-width:1.5px,color:#0B0F28
    style NSM fill:#EAF6FB,stroke:#2F7FB5,stroke-width:1.5px,color:#0B0F28
    style NKEY fill:#DEF6F0,stroke:#2BB39B,stroke-width:1.5px,color:#0B0F28
```

> Las tarjetas con **borde discontinuo** son las capas que protegen cada namespace:
> `RequestAuthentication` (JWT del realm `jconf`), `AuthorizationPolicy` (principal
> mTLS + rol por path) y `NetworkPolicy` (default deny + allowlist). El borde del
> clúster resume lo global: **Istio service mesh**, `PeerAuthentication STRICT`
> (mTLS en todos los sidecars) y `EnvoyFilter` con los `401/403` en JSON. El flujo
> `infra-gateway → agente → mcp-gateway → MCP` es el único permitido; Keycloak queda
> fuera de la malla (excepción documentada para JWKS y `/realms`). La SPA `front-ui`
> no está en el clúster: corre en Cloud Run y consume el borde (`/jconfperu` y
> `/realms`) o el agente de Cloud Run en el despliegue GCP.

| Namespace | Workloads | Transversal |
|---|---|---|
| `istio-ingress-infra` | `infra-gateway-istio` (Envoy Gateway API) | `Gateway infra-gateway` + HTTPRoutes; `ReferenceGrant` en `experience-interface` y `keycloak` |
| `experience-interface` | `agent-ai-quarkus` (2/2) | `RequestAuthentication` + `AuthorizationPolicy` (solo `sa/infra-gateway-istio`), `Telemetry`, `EnvoyFilter` 401/403 JSON, default-deny |
| `mcp-system` | `mcp-gateway-istio` (Envoy), `k8s-mcp-read` (2/2), `k8s-mcp-write` (2/2) | `RequestAuthentication`, `AuthorizationPolicy`, `DestinationRule ISTIO_MUTUAL`, `EnvoyFilter` 401/403 JSON, default-deny |
| `istio-system` | `istiod` | `PeerAuthentication STRICT` (malla completa) |
| `keycloak` | `keycloak` + Neon `keycloak-db` | fuera de la malla (JWKS en texto plano dentro del clúster) |
| `apps` | pods de demo (`CrashLoopBackOff`, `OOMKilled`, `Pending`, …) | diagnóstico del agente vía API server |

## Routing del Gateway API (`infra-gateway`)

| Path | Backend | Namespace | Nota |
|---|---|---|---|
| `/jconfperu/*` | `agent-ai-quarkus:8080` | `experience-interface` | `ReferenceGrant` cross-namespace |
| `/realms/*` | `keycloak:8080` | `keycloak` | sin rewrite: Keycloak sirve en `/realms/...` |

El `Gateway` (`infra-gateway`) y sus `HTTPRoute` viven en `istio-ingress-infra`. En
kind el `svc/infra-gateway-istio` queda con `ExternalIP` `<pending>`; el acceso es por
port-forward (`k8s/scripts/port-forward-gateway.sh`, local `:9090`).

El front (`front-ui`) tiene su propio routing en Cloud Run
(`gcp/cloudrun/front-ui/nginx.conf.template`): nginx sirve la SPA y hace proxy
same-origin de `/jconfperu` a `AGENT_URL` y de `/realms` a `KEYCLOAK_URL` (con
reescritura de `Origin`). Detalle en [`gcp-architecture.md`](gcp-architecture.md).

### mcp-gateway (plano de datos MCP)

Gateway independiente en `mcp-system` (`:8080`), separado de `infra-gateway` para que
las políticas JWT no afecten a `/jconfperu` ni a `/realms`. Sus HTTPRoute viven en el
mismo namespace que los backends, así que no necesitan `ReferenceGrant`.

| Path | Backend | Auth |
|---|---|---|
| `/mcp/read` | `k8s-mcp-read:9001` | JWT con rol `developer`, `operator` o `sre` |
| `/mcp/write` | `k8s-mcp-write:9002` | JWT con rol `operator` o `sre` |

- **AuthN/AuthZ**: `RequestAuthentication` (JWKS + issuer del realm `jconf`) y
  `AuthorizationPolicy` por path y `realm_access.roles`. Sin token → **403**;
  token inválido → **401**. El cuerpo es JSON con la forma de `ErrorResponseDto`
  y mensaje genérico (`envoyfilter-json-errors-mcp-gateway.yaml`); el detalle de
  la política queda en el access log del `istio-proxy`.
- **Rewrite**: el backend sirve en `/mcp`, así que la ruta externa (`/mcp/read`)
  se reescribe a `/mcp` antes de llegar al servidor.
- **Timeouts**: `request/backendRequest: 0s` porque el handshake MCP y las tool
  calls pueden exceder el timeout por defecto de Envoy (15s).
- **Aislamiento**: la `NetworkPolicy` solo deja entrar a los pods del gateway,
  así que el gateway es el único camino a los MCP (tampoco hay port-forward
  directo: el túnel va por kubelet y queda denegado).
- **Sesiones**: una réplica por servidor MCP; si se escala, hace falta
  `DestinationRule` con `consistentHash` por el header `Mcp-Session-Id`.
- **Alcance**: el gateway decide *qué servidor* puede invocar cada rol. No
  inspecciona el JSON-RPC, así que **no hay allowlist por tool**: eso lo cubren
  `read_only`/`disabled_tools` en los servidores y el RBAC del clúster.

### Mesh en el pod destino (`k8s/mesh/`)

El agente (`experience-interface`) y los MCP servers (`mcp-system`) corren con
sidecar (native sidecar, `2/2`) y ambos namespaces están etiquetados con
`istio.io/rev=default`:

- `meshwide/PeerAuthentication` **STRICT**: mTLS obligatorio en toda la malla.
- `RequestAuthentication` por pod: el sidecar revalida firma e `iss` del JWT.
- `AuthorizationPolicy` por pod: en los MCP solo el **principal** del gateway
  (`cluster.local/ns/mcp-system/sa/mcp-gateway-istio`); en el agente solo el del
  borde (`cluster.local/ns/istio-ingress-infra/sa/infra-gateway-istio`), ambos con
  el rol del realm.
- `DestinationRule` `ISTIO_MUTUAL` hacia los MCP servers.

Además, `k8s/networkpolicy/` aplica **default deny** en ambos namespaces con una
allowlist mínima (`infra-gateway`→agente, agente→`mcp-gateway`, `mcp-gateway`→MCP).
Resultado: texto plano entre pods → `connection reset`; tráfico de otra identidad →
denegado. Detalle y receta de demostración en `k8s/mesh/README.md`.

La **identidad** del usuario también se valida en el sidecar
(`mesh/agent/requestauthentication-agent.yaml`): el microservicio no verifica la
firma ni decide roles (`@RolesAllowed` eliminado, SmallRye JWT deshabilitado). El
sidecar publica el payload verificado en `x-jwt-payload`. Por eso el agente **solo
es alcanzable a través del `infra-gateway`** (`:9090` por port-forward): el
`port-forward` directo al pod conecta por loopback dentro del pod y el sidecar no
intercepta loopback.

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

## Capas de defensa (8)

| # | Capa | Mecanismo |
|---|---|---|
| 0 | Guardrails de entrada | `RequestGuard`: prompt injection, tamaño, intención destructiva → **422** |
| 1 | **JWT en la malla (agente)** | sidecar: `jwt_authn` valida firma/`iss` y `AuthorizationPolicy` exige el rol por path; la app **no** valida ni autoriza |
| 2 | **MCP gateway (borde)** | Envoy: `RequestAuthentication` + `AuthorizationPolicy` por path y rol → 401/403 |
| 3 | **Mesh en el destino** | sidecar: `jwt_authn` + `rbac` por **principal** (`sa/mcp-gateway-istio`, `sa/infra-gateway-istio`), `PeerAuthentication STRICT` global |
| 4 | **Aislamiento de red** | `NetworkPolicy` **default deny** en `experience-interface` y `mcp-system` + allowlist (`infra-gateway`→agente, agente→gateway, gateway→MCP 9001/9002) |
| 5 | MCP server | `read_only=true` (read) · `disabled_tools=[delete, exec, run]` (write) |
| 6 | Agente | `@McpToolBox` separa tools por `@AiService`; RAG off en Write |
| 7 | RBAC clúster | `mcp-view` → `view` · `mcp-edit` → `mcp-editor` sin `delete` |

Los `401/403` de las capas 1-3 los produce Envoy, pero devuelven el mismo JSON que
el `ErrorResponseDto` con un mensaje genérico
(`k8s/mesh/*/envoyfilter-json-errors-*.yaml`): el detalle de qué política negó la
petición solo queda en el access log del `istio-proxy` (`response_code_details`).

Además, un **guardrail de salida** (`SecretRedactionGuardrail`) redacta JWT,
claves y `password=...` en las respuestas del modelo.

## Protocolos

- **HTTP (navegador → Cloud Run front-ui)**: la SPA habla con su propio origin; el
  nginx del contenedor hace de proxy same-origin a `/jconfperu` y `/realms`; sin CORS.
  En kind (dev local/Postman) el borde equivalente es `infra-gateway` en `:9090`.
- **REST + JWT**: `/jconfperu` → agente (root path `/jconfperu/api/v1/agent-ai-quarkus`).
- **OIDC**: la SPA obtiene el token en Keycloak vía `/realms`.
- **MCP sobre Streamable HTTP**: agente y poller → `mcp-gateway` (`/mcp/read`,
  `/mcp/write`) con `Authorization: Bearer` (JWT del usuario, o service token
  `client_credentials` del cliente `agent-service` cuando no hay usuario, p. ej. el
  poller) → servidores MCP (`/mcp`).
- **Kubernetes API**: cada MCP server usa su propia ServiceAccount.
- **Gemini**: chat (`gemini-3.8-flash`) y embeddings (`gemini-embedding-001`).
