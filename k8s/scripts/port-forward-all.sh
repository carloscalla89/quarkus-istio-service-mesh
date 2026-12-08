#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Levanta los port-forward del demo y los detiene juntos:
#   - Gateway API (Istio): 9090 -> 80   (UI + /jconfperu + /realms)
#   - agente-ai-quarkus:   8080 -> 8080 (acceso directo, para Postman)
#   - keycloak:            8090 -> 8080 (acceso directo, para Postman)
#
# Uso:
#   ./port-forward-all.sh
#   AGENT_PORT=18080 GATEWAY_PORT=19090 ./port-forward-all.sh
# ---------------------------------------------------------------------------
set -euo pipefail

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

GW_PID=""
AGENT_PID=""
KC_PID=""

cleanup() {
  [ -n "${GW_PID}" ] && kill "${GW_PID}" 2>/dev/null || true
  [ -n "${AGENT_PID}" ] && kill "${AGENT_PID}" 2>/dev/null || true
  [ -n "${KC_PID}" ] && kill "${KC_PID}" 2>/dev/null || true
}
trap cleanup INT TERM EXIT

echo "Iniciando port-forward del Gateway, del agente y de Keycloak..."
"${DIR}/port-forward-gateway.sh" &
GW_PID=$!
"${DIR}/port-forward-agent.sh" &
AGENT_PID=$!
"${DIR}/port-forward-keycloak.sh" &
KC_PID=$!

echo
echo "UI (vía Gateway) : http://localhost:${GATEWAY_PORT:-9090}/"
echo "Agente directo   : http://localhost:${AGENT_PORT:-8080}/jconfperu/api/v1/agent-ai-quarkus"
echo "Keycloak directo : http://localhost:${KC_PORT:-8090}/realms/jconf"
echo "Ctrl+C para detener todo."
echo

wait
