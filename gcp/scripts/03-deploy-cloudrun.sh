#!/usr/bin/env bash
# Despliega el plano Cloud Run (agente native + front-ui) con la config
# declarativa de gcp/cloudrun/. Asume que las imágenes ya fueron publicadas
# (gcp/scripts/build-push-images.sh): aquí no se reconstruye nada.
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"

export SKIP_BUILD=1
exec bash "${ROOT_DIR}/gcp/cloudrun/deploy.sh"
