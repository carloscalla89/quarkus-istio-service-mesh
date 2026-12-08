#!/usr/bin/env bash
# Cloud Scheduler: refresca el snapshot aunque el agente esté a cero instancias.
set -euo pipefail
PROJECT_ID="${PROJECT_ID:?Define PROJECT_ID}"
REGION="${REGION:-us-central1}"
AGENT_URL=$(gcloud run services describe agent-ai-quarkus --region "$REGION" --project "$PROJECT_ID" --format='value(status.url)')
REFRESH_TOKEN=$(gcloud secrets versions access latest --secret=snapshot-refresh-token --project "$PROJECT_ID")
URI="${AGENT_URL}/jconfperu/api/v1/agent-ai-quarkus/internal/snapshot/refresh"

if gcloud scheduler jobs describe snapshot-refresh --location "$REGION" --project "$PROJECT_ID" >/dev/null 2>&1; then
  gcloud scheduler jobs update http snapshot-refresh \
    --location "$REGION" --project "$PROJECT_ID" \
    --schedule "*/1 * * * *" \
    --uri "$URI" \
    --http-method POST \
    --update-headers "X-Refresh-Token=${REFRESH_TOKEN}" \
    --attempt-deadline 60s >/dev/null
else
  gcloud scheduler jobs create http snapshot-refresh \
    --location "$REGION" --project "$PROJECT_ID" \
    --schedule "*/1 * * * *" \
    --uri "$URI" \
    --http-method POST \
    --headers "X-Refresh-Token=${REFRESH_TOKEN}" \
    --attempt-deadline 60s >/dev/null
fi

echo "scheduler listo -> $URI"
