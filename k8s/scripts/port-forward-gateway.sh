#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Port-forward del borde del demo (Gateway API / infra-gateway) al puerto local 8080.
# Expone el agente (/jconfperu) y Keycloak (/realms). La SPA (front-ui) vive en
# Cloud Run; en dev local usa este port-forward de su vite proxy.
#
# Uso:
#   ./port-forward-gateway.sh
#   GATEWAY_PORT=19090 ./port-forward-gateway.sh
# ---------------------------------------------------------------------------
set -euo pipefail

KCTX="${KCTX:-kind-k8s-demos-cluster}"
NAMESPACE="${GATEWAY_NAMESPACE:-istio-ingress-infra}"
SERVICE="${GATEWAY_SERVICE:-infra-gateway-istio}"
LOCAL_PORT="${GATEWAY_PORT:-8080}"
REMOTE_PORT="${REMOTE_PORT:-80}"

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
  echo "    GATEWAY_PORT=19090 ./port-forward-gateway.sh" >&2
  exit 1
fi

echo "Port-forward ${SERVICE} ${LOCAL_PORT} -> ${REMOTE_PORT} (contexto ${KCTX}, ns ${NAMESPACE})"
echo "Agente   : http://localhost:${LOCAL_PORT}/jconfperu/api/v1/agent-ai-quarkus"
echo "Keycloak : http://localhost:${LOCAL_PORT}/realms/jconf"
echo "Ctrl+C para detener."
echo

exec kubectl --context "${KCTX}" -n "${NAMESPACE}" port-forward "svc/${SERVICE}" "${LOCAL_PORT}:${REMOTE_PORT}"
