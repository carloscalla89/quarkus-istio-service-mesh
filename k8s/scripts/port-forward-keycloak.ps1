# ---------------------------------------------------------------------------
# Port-forward de Keycloak (svc/keycloak del namespace keycloak) al 8090.
#
# Uso (PowerShell):
#   .\port-forward-keycloak.ps1
#   .\port-forward-keycloak.ps1 -LocalPort 9090
# ---------------------------------------------------------------------------
param(
    [string]$Context   = "kind-k8s-demos-cluster",
    [string]$Namespace = "keycloak",
    [string]$Service   = "keycloak",
    [int]$LocalPort    = 8090,
    [int]$RemotePort   = 8080
)

if (Get-NetTCPConnection -LocalPort $LocalPort -State Listen -ErrorAction SilentlyContinue) {
    Write-Host "ERROR: el puerto local $LocalPort ya está en uso (port-forward previo?)." -ForegroundColor Red
    Write-Host "  Ciérralo o usa otro puerto, por ejemplo: -LocalPort 9191"
    exit 1
}

Write-Host "Port-forward $Service $LocalPort -> $RemotePort (contexto $Context, ns $Namespace)"
Write-Host "Token URL: http://localhost:$LocalPort/realms/jconf/protocol/openid-connect/token"
Write-Host "Ctrl+C para detener.`n"

kubectl --context $Context -n $Namespace port-forward "svc/$Service" "${LocalPort}:${RemotePort}"
