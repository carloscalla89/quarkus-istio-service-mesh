#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Despliega el plano de Cloud Run (agente native + front-ui) desde la config
# declarativa de gcp/cloudrun/.
#
# Uso:
#   PROJECT_ID=mi-proyecto bash gcp/cloudrun/deploy.sh
#   PROJECT_ID=mi-proyecto SKIP_BUILD=1 bash gcp/cloudrun/deploy.sh   # imagen ya publicada
#   PROJECT_ID=mi-proyecto TAG=v1 bash gcp/cloudrun/deploy.sh
#
# Requiere 00-bootstrap.sh (IPs estáticas, Artifact Registry) y 01-secrets.sh.
# ---------------------------------------------------------------------------
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$ROOT_DIR"

PROJECT_ID="${PROJECT_ID:?Define PROJECT_ID}"
REGION="${REGION:-us-central1}"
AR_REPO="${AR_REPO:-jconf}"
TAG="${TAG:-latest}"
# SKIP_BUILD=1: no construye ni publica front-ui; usa la imagen ya publicada.
SKIP_BUILD="${SKIP_BUILD:-0}"
PREFIX="${REGION}-docker.pkg.dev/${PROJECT_ID}/${AR_REPO}"

for cmd in gcloud sed; do
  command -v "$cmd" >/dev/null 2>&1 || { echo "Falta '$cmd' en el PATH"; exit 1; }
done

MCP_GW_IP=$(gcloud compute addresses describe mcp-gw-ip --region "$REGION" --project "$PROJECT_ID" --format='value(address)')
KC_IP=$(gcloud compute addresses describe keycloak-ip --region "$REGION" --project "$PROJECT_ID" --format='value(address)')

TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

# render <plantilla> <destino> KEY=VAL ...  → copia sustituyendo @KEY@ por VAL.
render() {
  local src="$1" dst="$2"; shift 2
  cp "$src" "$dst"
  local kv key val
  for kv in "$@"; do
    key="${kv%%=*}"; val="${kv#*=}"
    sed -i.bak "s|@${key}@|${val}|g" "$dst"
  done
  rm -f "$dst.bak"
}

# 1) front-ui: build + push (desde la raíz del repo; ver Dockerfile).
if [ "$SKIP_BUILD" != "1" ]; then
  command -v docker >/dev/null 2>&1 || { echo "Falta 'docker' en el PATH"; exit 1; }
  gcloud auth configure-docker "${REGION}-docker.pkg.dev" --quiet >/dev/null
  docker build -f gcp/cloudrun/front-ui/Dockerfile -t "${PREFIX}/front-ui:${TAG}" .
  docker push "${PREFIX}/front-ui:${TAG}"
else
  echo "SKIP_BUILD=1: se usa la imagen ${PREFIX}/front-ui:${TAG} ya publicada"
fi

# 2) Agente native (la imagen ya fue publicada por build-push-images.sh o a mano).
render gcp/cloudrun/agent/service.yaml "$TMP_DIR/agent-service.yaml" \
  REGION="$REGION" \
  IMAGE="${PREFIX}/agent-ai-quarkus:${TAG}" \
  MCP_GW_IP="$MCP_GW_IP" \
  KC_IP="$KC_IP"
gcloud run services replace "$TMP_DIR/agent-service.yaml" \
  --region "$REGION" --project "$PROJECT_ID"
# `services replace` no toca IAM: acceso público (invoker para allUsers).
gcloud run services add-iam-policy-binding agent-ai-quarkus \
  --region "$REGION" --project "$PROJECT_ID" \
  --member=allUsers --role=roles/run.invoker >/dev/null

AGENT_URL=$(gcloud run services describe agent-ai-quarkus --region "$REGION" --project "$PROJECT_ID" --format='value(status.url)')

# 3) front-ui: servicio declarativo (proxy same-origin a agente y Keycloak).
render gcp/cloudrun/front-ui/service.yaml "$TMP_DIR/front-ui-service.yaml" \
  REGION="$REGION" \
  IMAGE="${PREFIX}/front-ui:${TAG}" \
  AGENT_URL="$AGENT_URL" \
  KEYCLOAK_URL="http://${KC_IP}"
gcloud run services replace "$TMP_DIR/front-ui-service.yaml" \
  --region "$REGION" --project "$PROJECT_ID"
gcloud run services add-iam-policy-binding front-ui \
  --region "$REGION" --project "$PROJECT_ID" \
  --member=allUsers --role=roles/run.invoker >/dev/null

UI_URL=$(gcloud run services describe front-ui --region "$REGION" --project "$PROJECT_ID" --format='value(status.url)')
echo "AGENT_URL=$AGENT_URL"
echo "UI_URL=$UI_URL"
