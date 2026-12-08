# scripts — port-forward del demo

Scripts para exponer en local los servicios del clúster (kind `k8s-demos-cluster`)
sin depender de Ingress. Pensados para probar con Postman.

| Script | Destino | Puerto local → remoto |
|---|---|---|
| `port-forward-gateway.sh` / `.ps1` | `svc/agent-gateway-istio` (ns `front-apps`) | **9090** → 80 |
| `port-forward-agent.sh` / `.ps1` | `svc/agent-ai-quarkus` (ns `mcp-system`) | **8080** → 8080 |
| `port-forward-keycloak.sh` / `.ps1` | `svc/keycloak` (ns `keycloak`) | **8090** → 8080 |
| `port-forward-all.sh` / `.ps1` | gateway + agente + Keycloak | — |

## Uso

### Linux / macOS / Git Bash

```bash
cd k8s/scripts
chmod +x *.sh

./port-forward-agent.sh       # agente en http://localhost:8080
./port-forward-keycloak.sh    # Keycloak en http://localhost:8090
./port-forward-all.sh         # ambos en la misma terminal (Ctrl+C detiene los dos)
```

### Windows (PowerShell)

```powershell
cd k8s\scripts
.\port-forward-agent.ps1
.\port-forward-keycloak.ps1
.\port-forward-all.ps1        # abre dos ventanas, una por servicio
```

## Puertos configurables

Si el puerto por defecto está ocupado (en algunos equipos Docker Desktop usa el
8080 del host), cambia solo el puerto **local**:

```bash
AGENT_PORT=18080 ./port-forward-agent.sh      # bash
KC_PORT=9090     ./port-forward-keycloak.sh
```

```powershell
.\port-forward-agent.ps1 -LocalPort 18080     # PowerShell
.\port-forward-keycloak.ps1 -LocalPort 9090
```

## Variables de entorno (bash)

| Variable | Por defecto | Uso |
|---|---|---|
| `KCTX` | `kind-k8s-demos-cluster` | contexto de kubectl |
| `NAMESPACE` | `mcp-system` | namespace del agente |
| `AGENT_PORT` | `8080` | puerto local del agente |
| `KC_NAMESPACE` | `keycloak` | namespace de Keycloak |
| `KC_PORT` | `8090` | puerto local de Keycloak |

## URLs resultantes

- **UI (vía Gateway):** `http://localhost:9090/`
- Agente (directo): `http://localhost:8080/jconfperu/api/v1/agent-ai-quarkus/query` (y `/operate`)
- Keycloak (directo): `http://localhost:8090/realms/jconf/protocol/openid-connect/token`
- También a través del Gateway: `http://localhost:9090/jconfperu/...` y `http://localhost:9090/realms/jconf`
