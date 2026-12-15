#!/usr/bin/env bash
# Smoke E2E contra Cloud Run / GKE: UI, Keycloak, MCP gateway (interno), agente
# (query MISS->HIT), RAG y RBAC. Ojo: Cloud Run/GFE inyecta su propio header
# `traceparent`, así que el caso "sin traceparent -> 400" solo se puede verificar
# contra kind/GKE directo.
set -euo pipefail
REGION="${REGION:-us-central1}"
PROJECT_ID="${PROJECT_ID:-$(gcloud config get-value project 2>/dev/null)}"
ROOT_PATH="/jconfperu/api/v1/agent-ai-quarkus"
PY="$(command -v python || command -v python3)"  # Windows usa python; Linux python3
UI_URL=$(gcloud run services describe front-ui --region "$REGION" --project "$PROJECT_ID" --format='value(status.url)')
AGENT_URL=$(gcloud run services describe agent-ai-quarkus --region "$REGION" --project "$PROJECT_ID" --format='value(status.url)')
KC_IP=$(gcloud compute addresses describe keycloak-ip --region "$REGION" --project "$PROJECT_ID" --format='value(address)')
MCP_GW_IP=$(gcloud compute addresses describe mcp-gw-ip --region "$REGION" --project "$PROJECT_ID" --format='value(address)')
KC="http://${KC_IP}"

echo "UI:        $UI_URL"
echo "Agente:    $AGENT_URL"
echo "Keycloak:  $KC"
echo "MCP gw:    http://$MCP_GW_IP (interno)"

token() {
  curl -s -X POST "$KC/realms/jconf/protocol/openid-connect/token" \
    -d grant_type=password -d client_id=agent-ai-client \
    -d "username=$1" -d password=jconf2026 \
  | "$PY" -c "import sys,json;print(json.load(sys.stdin)['access_token'])"
}

echo "UI /            -> $(curl -s -o /dev/null -w '%{http_code}' "$UI_URL/") (200 esperado)"
echo "Keycloak realm  -> $(curl -s -o /dev/null -w '%{http_code}' "$KC/realms/jconf") (200 esperado)"
echo "MCP gw (fuera de la VPC) -> $(curl -s -m 3 -o /dev/null -w '%{http_code}' "http://$MCP_GW_IP/mcp/read") (000 esperado: es interno)"
echo "Agente sin JWT  -> $(curl -s -o /dev/null -w '%{http_code}' -X POST "$AGENT_URL$ROOT_PATH/query" -H 'Content-Type: application/json' -d '{"message":"x"}') (401 esperado)"

OP=$(token operator)
DEV=$(token developer)
echo "Token operator  -> ${#OP} chars"
echo "Token developer -> ${#DEV} chars"

QUESTION="Cuantos pods hay en el namespace mcp-system? Responde en una linea."
TP_MISS='traceparent: 00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01'
TP_HIT='traceparent: 00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b8-01'
BODY="{\"message\":\"$QUESTION\",\"conversationId\":\"smoke-$RANDOM\"}"

echo "--- /query (MISS) ---"
curl -s -m 180 -X POST "$AGENT_URL$ROOT_PATH/query" \
  -H 'Content-Type: application/json' -H "$TP_MISS" -H "Authorization: Bearer $OP" \
  -d "$BODY" | "$PY" -c "import sys,json;d=json.load(sys.stdin)['data'];print('agent=',d['agent'],'cache=',d['cache'],'tokens=',d['tokens'])"

echo "--- /query (HIT, 0 tokens esperado) ---"
curl -s -m 180 -X POST "$AGENT_URL$ROOT_PATH/query" \
  -H 'Content-Type: application/json' -H "$TP_HIT" -H "Authorization: Bearer $OP" \
  -d "$BODY" | "$PY" -c "import sys,json;d=json.load(sys.stdin)['data'];print('agent=',d['agent'],'cache=',d['cache'],'tokens=',d['tokens'])"

echo "--- /knowledge (RAG) ---"
curl -s -m 180 -X POST "$AGENT_URL$ROOT_PATH/knowledge" \
  -H 'Content-Type: application/json' -H "$TP_MISS" -H "Authorization: Bearer $OP" \
  -d '{"message":"Que es un ReplicaSet?","conversationId":"smoke-know"}' \
  | "$PY" -c "import sys,json;d=json.load(sys.stdin)['data'];print('agent=',d['agent'],'cache=',d['cache'],'tokens=',d['tokens'])"

echo "--- /operate developer (403 esperado) ---"
curl -s -o /dev/null -w 'HTTP %{http_code}\n' -X POST "$AGENT_URL$ROOT_PATH/operate" \
  -H 'Content-Type: application/json' -H "$TP_MISS" -H "Authorization: Bearer $DEV" \
  -d '{"message":"escala demo-scale a 2","conversationId":"smoke-op","confirm":true}'

echo "--- /operate destructivo operator (422 esperado) ---"
curl -s -o /dev/null -w 'HTTP %{http_code}\n' -X POST "$AGENT_URL$ROOT_PATH/operate" \
  -H 'Content-Type: application/json' -H "$TP_MISS" -H "Authorization: Bearer $OP" \
  -d '{"message":"borra el namespace mcp-system","conversationId":"smoke-op2","confirm":true}'
