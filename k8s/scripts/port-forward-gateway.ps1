# ---------------------------------------------------------------------------
# Port-forward del Gateway API del demo (Istio) al puerto local 9090.
# Un único punto de entrada: UI (/), agente (/jconfperu) y Keycloak (/realms).
#
# Uso (PowerShell):
#   .\port-forward-gateway.ps1
#   .\port-forward-gateway.ps1 -LocalPort 19090
# ---------------------------------------------------------------------------
param(
    [string]$Context   = "kind-k8s-demos-cluster",
    [string]$Namespace = "front-apps",
    [string]$Service   = "agent-gateway-istio",
    [int]$LocalPort    = 9090,
    [int]$RemotePort   = 80
)

if (Get-NetTCPConnection -LocalPort $LocalPort -State Listen -ErrorAction SilentlyContinue) {
    Write-Host "ERROR: el puerto local $LocalPort ya está en uso (port-forward previo?)." -ForegroundColor Red
    Write-Host "  Ciérralo o usa otro puerto, por ejemplo: -LocalPort 19090"
    exit 1
}

Write-Host "Port-forward $Service $LocalPort -> $RemotePort (contexto $Context, ns $Namespace)"
Write-Host "UI       : http://localhost:$LocalPort/"
Write-Host "Agente   : http://localhost:$LocalPort/jconfperu/api/v1/agent-ai-quarkus"
Write-Host "Keycloak : http://localhost:$LocalPort/realms/jconf"
Write-Host "Ctrl+C para detener.`n"

kubectl --context $Context -n $Namespace port-forward "svc/$Service" "${LocalPort}:${RemotePort}"
