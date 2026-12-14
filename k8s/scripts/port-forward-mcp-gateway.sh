#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Port-forward del MCP gateway (svc/mcp-gateway-istio) al puerto local 9091.
# Es el ÚNICO camino a k8s-mcp-read/k8s-mcp-write: la NetworkPolicy solo deja
# entrar a los pods del gateway, así que ya no hay port-forward directo a los MCP.
#
# Uso:
#   ./port-forward-mcp-gateway.sh                        # 9091 -> 8080
#   MCP_GW_PORT=19091 ./port-forward-mcp-gateway.sh      # si el 9091 está ocupado
# ---------------------------------------------------------------------------
set -euo pipefail

KCTX="${KCTX:-kind-k8s-demos-cluster}"
NAMESPACE="${NAMESPACE:-mcp-system}"
SERVICE="${SERVICE:-mcp-gateway-istio}"
LOCAL_PORT="${MCP_GW_PORT:-9091}"
REMOTE_PORT="${REMOTE_PORT:-8080}"

command -v kubectl >/dev/null 2>&1 || {
  echo "ERROR: kubectl no está en el PATH." >&2
  exit 1
}

# Avisa si el puerto local ya está ocupado (por ejemplo, un port-forward previo).
is_port_busy() {
  local port="$1"
  if command -v ss >/dev/null 2>&1; then
    ss -ltn 2>/dev/null | awk '{print $4}' | grep -qE "[:.]${port}$"
  elif command -v netstat >/dev/null 2>&1; then
    netstat -ano 2>/dev/null | grep -E "[:.]${port}[[:space:]]" | grep -qi listen
  else
    return 1
  fi
}

if is_port_busy "${LOCAL_PORT}"; then
  echo "ERROR: el puerto local ${LOCAL_PORT} ya está en uso." >&2
  echo "  Suele ser un port-forward previo. Ciérralo o usa otro puerto, por ejemplo:" >&2
  echo "    MCP_GW_PORT=19091 ./port-forward-mcp-gateway.sh" >&2
  exit 1
fi

echo "Port-forward ${SERVICE} ${LOCAL_PORT} -> ${REMOTE_PORT} (contexto ${KCTX}, ns ${NAMESPACE})"
echo "MCP read  : http://localhost:${LOCAL_PORT}/mcp/read   (Authorization: Bearer <token>)"
echo "MCP write : http://localhost:${LOCAL_PORT}/mcp/write  (solo operator/sre)"
echo "Ctrl+C para detener."
echo

# exec: al detener el script, se detiene el propio kubectl port-forward.
exec kubectl --context "${KCTX}" -n "${NAMESPACE}" port-forward "svc/${SERVICE}" "${LOCAL_PORT}:${REMOTE_PORT}"
