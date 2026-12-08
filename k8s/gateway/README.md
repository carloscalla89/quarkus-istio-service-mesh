# Gateway API — routing del demo (Istio)

Un único punto de entrada HTTP que reparte por path:

| Ruta | Backend | Namespace |
|---|---|---|
| `/jconfperu/*` | `agent-ai-quarkus:8080` | `mcp-system` |
| `/realms/*` | `keycloak:8080` | `keycloak` |
| `/*` | `agent-ui:80` | `front-apps` |

```
Browser ──► port-forward :9090 ──► istio agent-gateway-istio
                                        ├── /jconfperu → agent-ai-quarkus
                                        ├── /realms   → keycloak
                                        └── /         → agent-ui
```

## Aplicar (en orden)

```bash
C="--context kind-k8s-demos-cluster"
kubectl $C apply -f k8s/frontend/namespace.yaml
kubectl $C apply -f k8s/frontend/deployment.yaml -f k8s/frontend/service.yaml
kubectl $C apply -f k8s/gateway/gateway.yaml
kubectl $C apply -f k8s/gateway/referencegrant-agent.yaml
kubectl $C apply -f k8s/gateway/referencegrant-keycloak.yaml
kubectl $C apply -f k8s/gateway/httproute-ui.yaml -f k8s/gateway/httproute-api.yaml -f k8s/gateway/httproute-keycloak.yaml
```

## Verificar

```bash
kubectl $C -n front-apps get gateway,httproute
kubectl $C -n front-apps describe gateway agent-gateway     # Accepted / Programmed
kubectl $C -n front-apps get httproute -o wide              # ver hostnames/backends
```

`ExternalIP` del Gateway queda `<pending>` en kind (no hay LoadBalancer); el
acceso es por **port-forward** al Service que crea Istio:

```bash
kubectl $C -n front-apps port-forward svc/agent-gateway-istio 9090:80
# o: k8s/scripts/port-forward-gateway.sh
```

## Notas

- `ReferenceGrant` en `mcp-system` y `keycloak`: Gateway API exige permiso explícito
  para un `backendRef` cross-namespace.
- El route catch-all (`/`) pierde ante `/jconfperu` y `/realms` por especificidad de
  prefijo (así funciona Gateway API).
