# ---------------------------------------------------------------------------
# Port-forward del agente Quarkus (svc/agent-ai-quarkus) al puerto local 8080.
#
# Uso (PowerShell):
#   .\port-forward-agent.ps1
#   .\port-forward-agent.ps1 -LocalPort 18080   # si el 8080 del host está ocupado
# ---------------------------------------------------------------------------
param(
    [string]$Context   = "kind-k8s-demos-cluster",
    [string]$Namespace = "mcp-system",
    [string]$Service   = "agent-ai-quarkus",
    [int]$LocalPort    = 8080,
    [int]$RemotePort   = 8080
)

if (Get-NetTCPConnection -LocalPort $LocalPort -State Listen -ErrorAction SilentlyContinue) {
    Write-Host "ERROR: el puerto local $LocalPort ya está en uso (port-forward previo?)." -ForegroundColor Red
    Write-Host "  Ciérralo o usa otro puerto, por ejemplo: -LocalPort 18080"
    exit 1
}

Write-Host "Port-forward $Service $LocalPort -> $RemotePort (contexto $Context, ns $Namespace)"
Write-Host "Base URL: http://localhost:$LocalPort/jconfperu/api/v1/agent-ai-quarkus"
Write-Host "Ctrl+C para detener.`n"

kubectl --context $Context -n $Namespace port-forward "svc/$Service" "${LocalPort}:${RemotePort}"
