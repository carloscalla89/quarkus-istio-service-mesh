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
| [`front-ui/`](front-ui/) | SPA React + Vite que muestra la interacción MCP y los estados del clúster (se despliega en Cloud Run) |
| [`gcp/cloudrun/`](gcp/cloudrun/) | Configuración de Cloud Run del front: Dockerfile, nginx same-origin, `service.yaml` y `deploy.sh` |
| [`k8s/`](k8s/) | Manifiestos: namespaces, RBAC, MCP servers, `mcp-gateway`, NetworkPolicy, agente y borde Gateway API (`infra-gateway`) |
| [`keycloak/`](keycloak/) | Preconfiguración del realm `jconf` (usuarios developer/operator/sre) |
| [`docs/`](docs/) | Diagramas de arquitectura y componentes (Mermaid) |
| [`AGENTS.md`](AGENTS.md) | Guía para agentes de código y convenciones del repo |

## Arquitectura (resumen)

```
Navegador ─► Cloud Run front-ui (SPA React + nginx same-origin)
              ├── /          ─► SPA (estáticos)
              ├── /jconfperu  ─► agent-ai-quarkus (Cloud Run o ns experience-interface)
              └── /realms    ─► Keycloak (realm jconf)

En kind el borde del clúster es infra-gateway (Gateway API, ns istio-ingress-infra):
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

## Seguridad en capas (service mesh + mínimo privilegio)

La demo corre sobre **Istio service mesh**: el agente (`experience-interface`) y
los MCP servers (`mcp-system`) llevan sidecar (`2/2`) y todo el tráfico interno es
mTLS. Sobre esa base se apilan capas independientes, de modo que cada una
bloquearía por sí sola un acceso indebido:

| # | Capa | Recursos | Efecto |
|---|---|---|---|
| 1 | Transporte | **un único `PeerAuthentication`** (`default` en `istio-system`, `mode: STRICT`, ver `k8s/mesh/meshwide/peerauthentication-mtls-strict.yaml`) | Todo workload con sidecar exige mTLS; texto plano entre pods → `connection reset`. Keycloak queda fuera de la malla (excepción documentada para JWKS/token). |
| 2 | Red | `NetworkPolicy` **default-deny + allowlist** en `experience-interface` y `mcp-system` | Solo se abren tres flujos: `infra-gateway` → agente, agente → `mcp-gateway` y `mcp-gateway` → MCP servers. Ningún pod alcanza los MCP saltándose el gateway. |
| 3 | Identidad (authN) | `RequestAuthentication` con el realm `jconf` y JWKS de Keycloak | El sidecar valida firma e `iss` del JWT. En el agente el payload ya verificado se publica en `x-jwt-payload`; el microservicio **no** valida la firma (sin SmallRye JWT). |
| 4 | Autorización (authZ) | `AuthorizationPolicy` **ALLOW estrictas** (todo lo no listado → `403`) | Se exige **identidad mTLS** (ServiceAccount) + `requestPrincipals` (token válido) + **rol del realm por path**. |
| 5 | Aplicación | RBAC de Kubernetes (`view` / `mcp-editor`), `read_only` / `disabled_tools` de cada MCP, guardrails de entrada/salida y `traceparent` obligatorio | Un token válido no basta: el permiso efectivo sobre el clúster y sobre las tools se recorta también en la app y en los MCP servers. |

### Quién puede hablar con quién

| Origen → destino | Puerto | Control |
|---|---|---|
| `infra-gateway-istio` (ns `istio-ingress-infra`) → `agent-ai-quarkus` | 8080 | NetworkPolicy + AuthorizationPolicy: solo ese SA; `/query` y `/knowledge` → `developer`/`operator`/`sre`, `/operate` → `operator`/`sre` |
| `agent-ai-quarkus` → `mcp-gateway-istio` | 8080 | NetworkPolicy + JWT del usuario (o `client_credentials` del cliente `agent-service` para el poller) |
| `mcp-gateway-istio` → `k8s-mcp-read` / `k8s-mcp-write` | 9001 / 9002 | NetworkPolicy + AuthorizationPolicy por pod: solo el SA del gateway y el rol por path |
| cualquier otro pod → agente, gateway o MCP | — | **denegado** (default-deny) |

### Por qué cada uno va donde va

El `mcp-gateway` usa `requestPrincipals` y los MCP servers `principals`: son dos
identidades distintas y complementarias, no dos formas de escribir lo mismo.

| | `requestPrincipals` (mcp-gateway) | `principals` (MCP servers) |
|---|---|---|
| Identidad | **Del usuario** que trae el JWT | **Del workload** que abre la conexión (mTLS) |
| Origen | `sub` del token validado por `RequestAuthentication` | Certificado del cliente (`cluster.local/ns/<ns>/sa/<sa>`) |
| `["*"]` | cualquier petición con un JWT **válido** del realm `jconf` | — |
| Requiere | `RequestAuthentication` en el listener del gateway | mTLS STRICT entre gateway y MCP |
| Sin ello | sin token → principal vacío → `403` (token inválido → `401`) | sin certificado → principal vacío → `403` |

- **En el `mcp-gateway`** el cliente es variable (agente, `curl`, Postman por
  port-forward): se exige un **usuario autenticado con el rol del path**. Fijar
  `principals` aquí rompería a los clientes fuera de la malla (no tienen
  certificado) y es innecesario: el gateway es el borde de confianza del plano MCP.
- **En los MCP servers** el único llamador legítimo es el pod del gateway, así que se
  fija su identidad criptográfica: aunque otro pod de la malla (el propio agente o
  un pod comprometido) se saltara la NetworkPolicy con un JWT válido, su certificado
  no es `sa/mcp-gateway-istio` → `403`. Eso frena el movimiento lateral;
  `namespaces`/`serviceAccounts` no sirven porque se basan en labels.
- **El agente combina ambas** (`k8s/mesh/agent/authorizationpolicy-agent.yaml`):
  `principals` (solo `sa/infra-gateway-istio`) **+** `requestPrincipals` **+** rol.
- La condición por rol (`request.auth.claims[realm_access][roles]`) necesita JWT: en
  el MCP funciona porque el gateway reenvía el token (`forwardOriginalToken: true`)
  y el pod destino tiene su propio `RequestAuthentication`.

### Validación del token en varios puntos

El mismo JWT se revalida en cada salto, así que comprometer una capa no abre el
resto: **sidecar del agente** (firma + `iss`, y publica `x-jwt-payload`),
**`mcp-gateway`** (`jwt_authn` + rol por ruta) y **sidecar de cada MCP server**
(defensa en profundidad: firma + `iss` + rol). Los `401/403` los emite Envoy con
la forma del `ErrorResponseDto` (`k8s/mesh/*/envoyfilter-json-errors-*.yaml`); el
detalle de la política que negó el acceso queda en el access log del `istio-proxy`.

```bash
# verificación del aislamiento: desde el pod del agente, texto plano al MCP → no responde
kubectl --context kind-k8s-demos-cluster -n experience-interface \
  exec deploy/agent-ai-quarkus -c istio-proxy -- \
  curl -m 3 -s -o /dev/null -w '%{http_code}\n' \
  http://k8s-mcp-read.mcp-system.svc.cluster.local:9001/healthz   # 000
```

## Puesta en marcha

### 1. Clúster local (kind `k8s-demos`)

```bash
# Namespaces + RBAC + los dos MCP servers
kubectl --context kind-k8s-demos-cluster apply -f k8s/namespace.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/experience-interface/namespace.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/infra-gateway/namespace.yaml
kubectl --context kind-k8s-demos-cluster apply -f k8s/rbac
kubectl --context kind-k8s-demos-cluster apply -f k8s/mcp-read
kubectl --context kind-k8s-demos-cluster apply -f k8s/mcp-write

# Gateways (routing MCP + borde del demo)
kubectl --context kind-k8s-demos-cluster apply -f k8s/mcp-gateway
kubectl --context kind-k8s-demos-cluster apply -f k8s/infra-gateway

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

### 4. Desplegar el borde (`infra-gateway`) y el front (Cloud Run)

```bash
# Borde Gateway API (ns istio-ingress-infra): /jconfperu → agente, /realms → Keycloak
kubectl --context kind-k8s-demos-cluster apply -f k8s/infra-gateway/

# Front en Cloud Run (SPA + nginx same-origin): config y deploy en gcp/cloudrun/
PROJECT_ID=<tu-proyecto> bash gcp/cloudrun/deploy.sh
```

En **dev local** no hace falta Cloud Run: `cd front-ui && npm install && npm run dev`
sirve la SPA en `:5173` con proxy a `/jconfperu` y `/realms` en `localhost:9090`.

### 5. Probar (UI y Postman)

```bash
cd k8s/scripts
./port-forward-gateway.sh      # 9090 (infra-gateway: /jconfperu + /realms)
./port-forward-keycloak.sh     # 8090 (tokens)
```

- **UI en Cloud Run:** abre la `UI_URL` que imprime `gcp/cloudrun/deploy.sh` →
  login (operator/jconf2026) → chat, estado del clúster y operaciones.
- **UI en dev local:** abre **http://localhost:5173/** con el `infra-gateway` port-forwardeado.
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
