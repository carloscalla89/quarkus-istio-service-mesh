#!/usr/bin/env bash
# Despliega el agente en Cloud Run (native) y la UI (nginx + proxy).
set -euo pipefail
PROJECT_ID="${PROJECT_ID:?Define PROJECT_ID}"
REGION="${REGION:-us-central1}"
AR="${AR_REPO:-jconf}"
TAG="${TAG:-latest}"
IMAGE_PREFIX="${REGION}-docker.pkg.dev/${PROJECT_ID}/${AR}"

MCP_GW_IP=$(gcloud compute addresses describe mcp-gw-ip --region "$REGION" --project "$PROJECT_ID" --format='value(address)')
KC_IP=$(gcloud compute addresses describe keycloak-ip --region "$REGION" --project "$PROJECT_ID" --format='value(address)')

gcloud run deploy agent-ai-quarkus \
  --image "${IMAGE_PREFIX}/agent-ai-quarkus:${TAG}" \
  --region "$REGION" --platform managed --allow-unauthenticated \
  --min-instances=0 --max-instances=10 --timeout=900 --memory=1Gi --cpu=1 \
  --set-env-vars "MCP_READ_URL=http://${MCP_GW_IP}/mcp/read,MCP_WRITE_URL=http://${MCP_GW_IP}/mcp/write,JWT_ISSUER=http://keycloak.keycloak.svc.cluster.local:8080/realms/jconf,JWT_PUBLIC_KEY_LOCATION=http://${KC_IP}/realms/jconf/protocol/openid-connect/certs,KEYCLOAK_TOKEN_URL=http://${KC_IP}/realms/jconf/protocol/openid-connect/token,KEYCLOAK_CLIENT_ID=agent-service" \
  --network default --subnet default --vpc-egress private-ranges-only \
  --set-secrets "GEMINI_API_KEY=gemini-api-key:latest,DB_URL=agent-db-url:latest,DB_USER=agent-db-user:latest,DB_PASSWORD=agent-db-password:latest,KEYCLOAK_CLIENT_SECRET=agent-service-secret:latest,SNAPSHOT_REFRESH_TOKEN=snapshot-refresh-token:latest"

AGENT_URL=$(gcloud run services describe agent-ai-quarkus --region "$REGION" --project "$PROJECT_ID" --format='value(status.url)')

gcloud run deploy k8s-ui \
  --image "${IMAGE_PREFIX}/k8s-ui:${TAG}" \
  --region "$REGION" --platform managed --allow-unauthenticated \
  --min-instances=1 --max-instances=5 --timeout=300 --memory=256Mi --cpu=1 \
  --set-env-vars "AGENT_URL=${AGENT_URL},KEYCLOAK_URL=http://${KC_IP}"

UI_URL=$(gcloud run services describe k8s-ui --region "$REGION" --project "$PROJECT_ID" --format='value(status.url)')
echo "AGENT_URL=$AGENT_URL"
echo "UI_URL=$UI_URL"
