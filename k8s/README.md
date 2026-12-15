# Manifiestos del clúster (kind `k8s-demos`)

Todo lo que se despliega en el clúster para el demo, repartido en cuatro
namespaces: `istio-ingress-infra` (borde Gateway API `infra-gateway`),
`experience-interface` (agente), `mcp-system` (gateway MCP + servidores MCP) y
`keycloak`. La SPA (`front-ui`) **no** vive en el clúster: se despliega en Cloud Run
con la configuración de [`../gcp/cloudrun/`](../gcp/cloudrun/).

## Orden de aplicación

```bash
# 1) Namespaces
kubectl --context kind-k8s-demos-cluster apply -f namespace.yaml
kubectl --context kind-k8s-demos-cluster apply -f experience-interface/namespace.yaml
kubectl --context kind-k8s-demos-cluster apply -f infra-gateway/namespace.yaml

# 2) RBAC (ServiceAccounts + ClusterRoles + bindings de los MCP)
kubectl --context kind-k8s-demos-cluster apply -f rbac/

# 3) Servidores MCP (config TOML + Deployment + Service)
kubectl --context kind-k8s-demos-cluster apply -f mcp-read/
kubectl --context kind-k8s-demos-cluster apply -f mcp-write/

# 4) Gateways: MCP (routing /mcp/read y /mcp/write) y borde del demo
kubectl --context kind-k8s-demos-cluster apply -f mcp-gateway/
kubectl --context kind-k8s-demos-cluster apply -f infra-gateway/

# 5) Mesh: sidecars (2/2) en ambos namespaces + políticas Istio de los dos planos
./scripts/enable-mesh-mcp.sh
kubectl --context kind-k8s-demos-cluster apply -R -f mesh/

# 6) Agente (escucha al infra-gateway y el agente apunta al mcp-gateway)
kubectl --context kind-k8s-demos-cluster apply -f experience-interface/

# 7) Aislamiento de red al final (default deny + allowlist)
kubectl --context kind-k8s-demos-cluster apply -f networkpolicy/
```

## MCP gateway y aislamiento

El plano de datos MCP tiene su propio Gateway (`mcp-gateway`, namespace `mcp-system`,
listener `:8080`), separado del `infra-gateway` del borde:

| Path | Backend | Roles |
|---|---|---|
| `/mcp/read` | `k8s-mcp-read:9001` | `developer`, `operator`, `sre` |
| `/mcp/write` | `k8s-mcp-write:9002` | `operator`, `sre` |

- `RequestAuthentication` valida el JWT del realm `jconf`; `AuthorizationPolicy`
  comprueba el rol por path (sin token → `403`, token inválido → `401`). Viven en
  `mesh/mcp-gateway/`.
- Las rutas reescriben a `/mcp` (el path externo identifica el servidor) y fijan
  `timeouts: 0s` para el handshake MCP y las tool calls largas.
- `networkpolicy/mcp-ingress-gateway-only.yaml` deja entrar **solo** a los pods del
  gateway: ni el agente ni un pod de `experience-interface` llegan a los MCP
  directamente.
- El agente necesita las credenciales `client_credentials` del cliente
  `agent-service` (Secret `keycloak-service-client` en `experience-interface`)
  porque el poller del snapshot llama al gateway sin usuario en contexto.

## Aislamiento de red (default deny)

`networkpolicy/` combina un **deny-all** por namespace con una allowlist mínima:

| From → To | Puerto | Archivo |
|---|---|---|
| pods del `infra-gateway` (ns `istio-ingress-infra`) → agente | 8080 | `experience-interface-allow-edge.yaml` |
| agente → pods del `mcp-gateway` | 8080 | `mcp-ingress-agent-to-gateway.yaml` |
| pods del `mcp-gateway` → `k8s-mcp-read` / `write` | 9001/9002 | `mcp-ingress-gateway-only.yaml` |
| cualquier otro tráfico entre `experience-interface` y `mcp-system` | — | **denegado** (`*-default-deny-ingress.yaml`) |

El `infra-gateway` hacia `/realms` (Keycloak) no lleva netpol: se mantiene abierto
como borde north-south del demo local.

## Mesh: sidecars, authN/authZ por pod y mTLS estricta

`mesh/` añade la segunda capa: los pods de los MCP (en `mcp-system`) y el agente
(en `experience-interface`) corren con sidecar (`2/2`, native sidecar de Kubernetes
1.36) y ambos namespaces llevan `istio.io/rev=default`.

| Recurso | Efecto |
|---|---|
| `meshwide/PeerAuthentication` (`STRICT`) | mTLS obligatorio para todo workload con sidecar; **sin mTLS no se entra** |
| `mcp-servers/RequestAuthentication` | el sidecar revalida el JWT (firma + `iss`) |
| `mcp-servers/AuthorizationPolicy` | solo el principal `sa/mcp-gateway-istio` con rol del realm |
| `mcp-servers/DestinationRule` | `ISTIO_MUTUAL` explícito y sin recortar conexiones SSE |
| `agent/RequestAuthentication` | valida el JWT en su sidecar y publica `x-jwt-payload` |
| `agent/AuthorizationPolicy` | solo el principal `sa/infra-gateway-istio` (ns `istio-ingress-infra`) + roles por path |
| `agent/Telemetry` + `EnvoyFilter` | access log y errores 401/403 como JSON genérico |

Resultado: texto plano al MCP → `connection reset`; otra identidad → denegado.
Keycloak queda fuera de la malla (excepción documentada). Receta de demo y
rollback (`scripts/enable-mesh-mcp.sh --revert`) en
[`mesh/README.md`](mesh/README.md).

## Separación de responsabilidades (lectura vs escritura)

| Servidor | SA | RBAC | Guardrail MCP |
|---|---|---|---|
| `k8s-mcp-read` (9001) | `mcp-view` → ClusterRole `view` | solo lectura a nivel API | `read_only = true` |
| `k8s-mcp-write` (9002) | `mcp-edit` → ClusterRole `mcp-editor` | create/update/patch, **sin delete** | `disabled_tools = [delete, exec, run]` |

Ambos son la imagen `quay.io/containers/kubernetes_mcp_server:latest` (Go nativo)
y configuran su transporte **Streamable HTTP** en `/mcp` mediante un ConfigMap TOML
montado en `/etc/mcp`.

## Agente (namespace `experience-interface`)

El agente se despliega después de construir su imagen (ver `agent-ai-quarkus/Dockerfile`):

```bash
kubectl --context kind-k8s-demos-cluster -n experience-interface create secret generic gemini-api-key \
  --from-literal=GEMINI_API_KEY=<tu-clave>   # una sola vez (plantilla: experience-interface/secret-gemini.yaml.example)

# Conexión a PostgreSQL (Neon) para memoria y RAG
kubectl --context kind-k8s-demos-cluster -n experience-interface create secret generic neon-db \
  --from-literal=DB_URL='jdbc:postgresql://<host>/conversational?sslmode=require&channelBinding=require' \
  --from-literal=DB_USER='<usuario>' \
  --from-literal=DB_PASSWORD='<password>'   # plantilla: experience-interface/secret-neon-db.yaml.example

# Credenciales del cliente de servicio (client_credentials) para el poller
kubectl --context kind-k8s-demos-cluster -n experience-interface create secret generic keycloak-service-client \
  --from-literal=CLIENT_SECRET='<secret del cliente agent-service>'   # plantilla: experience-interface/secret-keycloak-service.yaml.example

kubectl --context kind-k8s-demos-cluster apply -f experience-interface/
```

## Port-forward del demo (scripts)

La carpeta [`scripts/`](scripts/) tiene los port-forward listos para probar con Postman:

```bash
cd scripts
./port-forward-gateway.sh        # infra-gateway en :9090
./port-forward-keycloak.sh       # Keycloak en :8090
```

| Script | Destino | Puerto local |
|---|---|---|
| `port-forward-gateway.sh` | `svc/infra-gateway-istio` (ns `istio-ingress-infra`) | `9090` |
| `port-forward-mcp-gateway.sh` | `svc/mcp-gateway-istio` (ns `mcp-system`) | `9091` |
| `port-forward-agent.sh` | `svc/agent-ai-quarkus` (ns `experience-interface`) | `8080` |
| `port-forward-keycloak.sh` | `svc/keycloak` (ns `keycloak`) | `8090` |

Si el 8080 del host está ocupado: `AGENT_PORT=18080 ./port-forward-agent.sh`.
Ver [`scripts/README.md`](scripts/README.md), que describe qué levantar según el
escenario (dev local, agente en kind o UI).

## Verificación

```bash
kubectl --context kind-k8s-demos-cluster -n experience-interface get pods,svc
kubectl --context kind-k8s-demos-cluster -n mcp-system get pods,svc,gateway,httproute,networkpolicy
kubectl --context kind-k8s-demos-cluster -n istio-ingress-infra get gateway,httproute,pods

# MCP gateway: sin token debe dar 403 y con token de developer, 200
cd scripts && ./port-forward-mcp-gateway.sh &
curl -s -o /dev/null -w '%{http_code}\n' -X POST localhost:9091/mcp/read \
  -H 'Content-Type: application/json' -d '{}'          # 403

# Aislamiento: ningún pod fuera de la allowlist alcanza los MCP (timeout)
kubectl --context kind-k8s-demos-cluster -n experience-interface exec \
  deploy/agent-ai-quarkus -c istio-proxy -- \
  curl -m 3 -s -o /dev/null -w '%{http_code}\n' http://k8s-mcp-read.mcp-system.svc.cluster.local:9001/healthz   # 000
```

## Pods de demo (diagnóstico de estados)

La carpeta [`demo/`](demo/) trae 5 pods (namespace `apps`, etiqueta `demo=jconf26`)
para practicar el diagnóstico del agente: `Running`, `CrashLoopBackOff`,
`ImagePullBackOff`, `OOMKilled` y `Pending`. Ver [`demo/README.md`](demo/README.md).

## Frontend (Cloud Run) + borde `infra-gateway`

- El frontend (`front-ui`, SPA React + nginx) ya **no** se despliega en el clúster:
  su build y su despliegue viven en [`../gcp/cloudrun/`](../gcp/cloudrun/). En local
  se sirve con `npm run dev` (`front-ui/vite.config.ts` hace proxy a `:9090`).
- [`infra-gateway/`](infra-gateway/): namespace `istio-ingress-infra` con el `Gateway`
  (Istio) `infra-gateway` y sus `HTTPRoute`s: `/jconfperu` → `agent-ai-quarkus`,
  `/realms` → `keycloak`. Incluye los `ReferenceGrant` cross-namespace en
  `experience-interface` y `keycloak`.

```bash
kubectl --context kind-k8s-demos-cluster apply -f infra-gateway/namespace.yaml
kubectl --context kind-k8s-demos-cluster apply -f infra-gateway/
kubectl --context kind-k8s-demos-cluster -n istio-ingress-infra port-forward svc/infra-gateway-istio 9090:80
```
