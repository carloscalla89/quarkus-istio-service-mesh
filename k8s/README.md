# Manifiestos del clúster (kind `k8s-demos`)

Todo lo que se despliega en el clúster para el demo, en el namespace `mcp-system`.

## Orden de aplicación

```bash
# 1) Namespace
kubectl --context kind-k8s-demos-cluster apply -f namespace.yaml

# 2) RBAC (ServiceAccounts + ClusterRoles + bindings)
kubectl --context kind-k8s-demos-cluster apply -f rbac/

# 3) Servidores MCP (config TOML + Deployment + Service)
kubectl --context kind-k8s-demos-cluster apply -f mcp-read/
kubectl --context kind-k8s-demos-cluster apply -f mcp-write/
```

## Separación de responsabilidades (lectura vs escritura)

| Servidor | SA | RBAC | Guardrail MCP |
|---|---|---|---|
| `k8s-mcp-read` (9001) | `mcp-view` → ClusterRole `view` | solo lectura a nivel API | `read_only = true` |
| `k8s-mcp-write` (9002) | `mcp-edit` → ClusterRole `mcp-editor` | create/update/patch, **sin delete** | `disabled_tools = [delete, exec, run]` |

Ambos son la imagen `quay.io/containers/kubernetes_mcp_server:latest` (Go nativo)
y configuran su transporte **Streamable HTTP** en `/mcp` mediante un ConfigMap TOML
montado en `/etc/mcp`.

## Agente

El agente se despliega después de construir su imagen (ver `agent-ai-quarkus/Dockerfile`):

```bash
kubectl --context kind-k8s-demos-cluster -n mcp-system create secret generic gemini-api-key \
  --from-literal=GEMINI_API_KEY=<tu-clave>   # una sola vez (plantilla: agent/secret-gemini.yaml.example)

# Conexión a PostgreSQL (Neon) para memoria y RAG
kubectl --context kind-k8s-demos-cluster -n mcp-system create secret generic neon-db \
  --from-literal=DB_URL='jdbc:postgresql://<host>/conversational?sslmode=require&channelBinding=require' \
  --from-literal=DB_USER='<usuario>' \
  --from-literal=DB_PASSWORD='<password>'   # plantilla: agent/secret-neon-db.yaml.example

kubectl --context kind-k8s-demos-cluster apply -f agent/deployment.yaml
kubectl --context kind-k8s-demos-cluster apply -f agent/service.yaml
```

## Port-forward del demo (scripts)

La carpeta [`scripts/`](scripts/) tiene los port-forward listos para probar con Postman:

```bash
cd scripts
./port-forward-all.sh          # agente en :8080 y Keycloak en :8090
```

| Script | Destino | Puerto local |
|---|---|---|
| `port-forward-agent.sh` / `.ps1` | `svc/agent-ai-quarkus` (ns `mcp-system`) | `8080` |
| `port-forward-keycloak.sh` / `.ps1` | `svc/keycloak` (ns `keycloak`) | `8090` |

Si el 8080 del host está ocupado: `AGENT_PORT=18080 ./port-forward-agent.sh`
(o `.\port-forward-agent.ps1 -LocalPort 18080`). Ver [`scripts/README.md`](scripts/README.md).

## Verificación

```bash
kubectl --context kind-k8s-demos-cluster -n mcp-system get pods,svc
# Healthz de los MCP servers
kubectl --context kind-k8s-demos-cluster -n mcp-system port-forward svc/k8s-mcp-read 9001:9001 &
curl -s localhost:9001/healthz
```

## Pods de demo (diagnóstico de estados)

La carpeta [`demo/`](demo/) trae 5 pods (namespace `apps`, etiqueta `demo=jconf26`)
para practicar el diagnóstico del agente: `Running`, `CrashLoopBackOff`,
`ImagePullBackOff`, `OOMKilled` y `Pending`. Ver [`demo/README.md`](demo/README.md).

## Frontend + Gateway API

- [`frontend/`](frontend/): namespace `front-apps` con el Deployment/Service de la
  SPA React (`agent-ui`), servida por nginx como estáticos.
- [`gateway/`](gateway/): `Gateway` (Istio) y `HTTPRoute`s que enrutan un único
  punto de entrada HTTP: `/` → `agent-ui`, `/jconfperu` → `agent-ai-quarkus`,
  `/realms` → `keycloak`. Incluye los `ReferenceGrant` cross-namespace.

```bash
kubectl --context kind-k8s-demos-cluster apply -f frontend/namespace.yaml
kubectl --context kind-k8s-demos-cluster apply -f frontend/
kubectl --context kind-k8s-demos-cluster apply -f gateway/
kubectl --context kind-k8s-demos-cluster -n front-apps port-forward svc/agent-gateway-istio 9090:80
```
