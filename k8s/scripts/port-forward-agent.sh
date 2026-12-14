#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Port-forward del agente Quarkus (svc/agent-ai-quarkus) al puerto local 8080.
#
# Uso:
#   ./port-forward-agent.sh                    # 8080 -> 8080 (por defecto)
#   AGENT_PORT=18080 ./port-forward-agent.sh   # si el 8080 del host está ocupado
# ---------------------------------------------------------------------------
set -euo pipefail

KCTX="${KCTX:-kind-k8s-demos-cluster}"
NAMESPACE="${NAMESPACE:-experience-interface}"
SERVICE="${SERVICE:-agent-ai-quarkus}"
LOCAL_PORT="${AGENT_PORT:-8080}"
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
  echo "    AGENT_PORT=18080 ./port-forward-agent.sh" >&2
  exit 1
fi

echo "Port-forward ${SERVICE} ${LOCAL_PORT} -> ${REMOTE_PORT} (contexto ${KCTX}, ns ${NAMESPACE})"
echo "Base URL: http://localhost:${LOCAL_PORT}/jconfperu/api/v1/agent-ai-quarkus"
echo "Ctrl+C para detener."
echo

# exec: al detener el script, se detiene el propio kubectl port-forward.
exec kubectl --context "${KCTX}" -n "${NAMESPACE}" port-forward "svc/${SERVICE}" "${LOCAL_PORT}:${REMOTE_PORT}"
