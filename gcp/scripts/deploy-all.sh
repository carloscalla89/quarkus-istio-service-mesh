#!/usr/bin/env bash
# Despliegue completo de las aplicaciones en GCP, por scripts (sin CI).
# Asume que 00-bootstrap y 01-secrets ya se ejecutaron una vez.
# Uso:
#   PROJECT_ID=mi-proyecto bash gcp/scripts/deploy-all.sh
#   SKIP_BUILD=1 PROJECT_ID=mi-proyecto bash gcp/scripts/deploy-all.sh
#   SKIP_GKE=1 PROJECT_ID=mi-proyecto bash gcp/scripts/deploy-all.sh  # solo apps
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$ROOT_DIR"

PROJECT_ID="${PROJECT_ID:?Define PROJECT_ID}"
export PROJECT_ID
export REGION="${REGION:-us-central1}"
export TAG="${TAG:-latest}"
SKIP_BUILD="${SKIP_BUILD:-0}"
SKIP_GKE="${SKIP_GKE:-0}"

if [ "$SKIP_BUILD" != "1" ]; then
  bash gcp/scripts/build-push-images.sh
else
  echo "SKIP_BUILD=1: se usan las imágenes ya publicadas (tag $TAG)"
fi

if [ "$SKIP_GKE" != "1" ]; then
  bash gcp/scripts/02-deploy-gke.sh
else
  echo "SKIP_GKE=1: se omite el plano de datos en GKE"
fi

bash gcp/scripts/03-deploy-cloudrun.sh
bash gcp/scripts/04-scheduler.sh
bash gcp/scripts/05-smoke.sh

echo
echo "Despliegue terminado."
echo "UI:     $(gcloud run services describe agent-ui --region "$REGION" --project "$PROJECT_ID" --format='value(status.url)')"
echo "Agente: $(gcloud run services describe agent-ai-quarkus --region "$REGION" --project "$PROJECT_ID" --format='value(status.url)')"
