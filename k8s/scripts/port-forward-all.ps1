# ---------------------------------------------------------------------------
# Levanta los port-forward del demo en ventanas separadas:
#   - Gateway API (Istio): 9090 -> 80   (UI + /jconfperu + /realms)
#   - agente-ai-quarkus:   8080 -> 8080 (acceso directo, para Postman)
#   - keycloak:            8090 -> 8080 (acceso directo, para Postman)
#
# Uso (PowerShell):
#   .\port-forward-all.ps1
# ---------------------------------------------------------------------------
param(
    [string]$Context    = "kind-k8s-demos-cluster",
    [int]$GatewayPort   = 9090,
    [int]$AgentPort     = 8080,
    [int]$KeycloakPort  = 8090
)

$scriptDir = $PSScriptRoot

$gw = Start-Process powershell -PassThru -ArgumentList @(
    "-NoExit", "-File", (Join-Path $scriptDir "port-forward-gateway.ps1"),
    "-Context", $Context, "-LocalPort", $GatewayPort
)
$kc = Start-Process powershell -PassThru -ArgumentList @(
    "-NoExit", "-File", (Join-Path $scriptDir "port-forward-keycloak.ps1"),
    "-Context", $Context, "-LocalPort", $KeycloakPort
)
$agent = Start-Process powershell -PassThru -ArgumentList @(
    "-NoExit", "-File", (Join-Path $scriptDir "port-forward-agent.ps1"),
    "-Context", $Context, "-LocalPort", $AgentPort
)

Write-Host "UI (Gateway)     : http://localhost:$GatewayPort/"
Write-Host "Agente directo   : http://localhost:$AgentPort/jconfperu/api/v1/agent-ai-quarkus"
Write-Host "Keycloak directo : http://localhost:$KeycloakPort/realms/jconf"
Write-Host "Se abrieron tres ventanas; ciérralas (o Ctrl+C) para detener."
Write-Host "PIDs: gateway=$($gw.Id) keycloak=$($kc.Id) agente=$($agent.Id)"
