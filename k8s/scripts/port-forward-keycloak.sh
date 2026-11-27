#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Port-forward de Keycloak (svc/keycloak del namespace keycloak) al 8090.
#
# Uso:
#   ./port-forward-keycloak.sh                 # 8090 -> 8080 (por defecto)
#   KC_PORT=9090 ./port-forward-keycloak.sh    # cambiar el puerto local
# ---------------------------------------------------------------------------
set -euo pipefail

KCTX="${KCTX:-kind-k8s-demos-cluster}"
NAMESPACE="${KC_NAMESPACE:-keycloak}"
SERVICE="${KC_SERVICE:-keycloak}"
LOCAL_PORT="${KC_PORT:-8090}"
REMOTE_PORT="${KC_REMOTE_PORT:-8080}"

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
  echo "    KC_PORT=9191 ./port-forward-keycloak.sh" >&2
  exit 1
fi

echo "Port-forward ${SERVICE} ${LOCAL_PORT} -> ${REMOTE_PORT} (contexto ${KCTX}, ns ${NAMESPACE})"
echo "Token URL: http://localhost:${LOCAL_PORT}/realms/jconf/protocol/openid-connect/token"
echo "Ctrl+C para detener."
echo

# exec: al detener el script, se detiene el propio kubectl port-forward.
exec kubectl --context "${KCTX}" -n "${NAMESPACE}" port-forward "svc/${SERVICE}" "${LOCAL_PORT}:${REMOTE_PORT}"
