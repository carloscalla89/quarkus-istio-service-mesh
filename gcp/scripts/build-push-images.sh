#!/usr/bin/env bash
# Construye y publica las 3 imágenes en Artifact Registry (sin CI).
# Uso:
#   PROJECT_ID=mi-proyecto bash gcp/scripts/build-push-images.sh
#   TAG=v1 ONLY=ui PROJECT_ID=mi-proyecto bash gcp/scripts/build-push-images.sh
set -euo pipefail

# Independiente del directorio desde donde se invoque: siempre opera en la raíz.
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$ROOT_DIR"

PROJECT_ID="${PROJECT_ID:?Define PROJECT_ID}"
REGION="${REGION:-us-central1}"
AR="${AR_REPO:-jconf}"
TAG="${TAG:-latest}"
# all | agent | bff | ui  (útil para reconstruir solo una imagen)
ONLY="${ONLY:-all}"
# Argumentos extra para el build native (ej. -Dquarkus.native.builder-heap-size=4g)
NATIVE_ARGS="${NATIVE_ARGS:--Dquarkus.native.builder-heap-size=4g}"

PREFIX="${REGION}-docker.pkg.dev/${PROJECT_ID}/${AR}"

for cmd in gcloud docker mvn; do
  command -v "$cmd" >/dev/null 2>&1 || { echo "Falta '$cmd' en el PATH"; exit 1; }
done
docker info >/dev/null 2>&1 || { echo "Docker no está corriendo"; exit 1; }

builds_agent=false; builds_bff=false; builds_ui=false
case "$ONLY" in
  all)   builds_agent=true; builds_bff=true; builds_ui=true ;;
  agent) builds_agent=true ;;
  bff)   builds_bff=true ;;
  ui)    builds_ui=true ;;
  *) echo "ONLY inválido: $ONLY (usa all|agent|bff|ui)"; exit 1 ;;
esac

echo "Proyecto: $PROJECT_ID | Región: $REGION | Repo: $AR | Tag: $TAG | ONLY: $ONLY"

# Docker necesita credenciales para el registry de la región.
gcloud auth configure-docker "${REGION}-docker.pkg.dev" --quiet >/dev/null

push() {
  local image="$1"
  echo "Push $image"
  docker push "$image"
}

if $builds_agent; then
  echo "==> Native agent-ai-quarkus"
  (cd agent-ai-quarkus && mvn -q -B -DskipTests clean package -Pnative $NATIVE_ARGS)
  docker build -t "${PREFIX}/agent-ai-quarkus:${TAG}" agent-ai-quarkus
  push "${PREFIX}/agent-ai-quarkus:${TAG}"
fi

if $builds_bff; then
  echo "==> Native agent-bff"
  (cd agent-bff && mvn -q -B -DskipTests clean package -Pnative $NATIVE_ARGS)
  docker build -t "${PREFIX}/agent-bff:${TAG}" agent-bff
  push "${PREFIX}/agent-bff:${TAG}"
fi

if $builds_ui; then
  echo "==> UI (React + nginx, multi-stage)"
  docker build -f agent-ui/Dockerfile.cloudrun -t "${PREFIX}/agent-ui:${TAG}" agent-ui
  push "${PREFIX}/agent-ui:${TAG}"
fi

echo "Imágenes publicadas en ${PREFIX} (tag ${TAG})"
