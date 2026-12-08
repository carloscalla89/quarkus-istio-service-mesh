#!/usr/bin/env bash
# Secret Manager: fuente única. Usa variables de entorno o pregunta el valor.
set -euo pipefail
PROJECT_ID="${PROJECT_ID:?Define PROJECT_ID}"

create() {
  local name="$1" value="$2"
  if [ -z "${value:-}" ]; then
    read -r -s -p "Valor para '$name': " value; echo
  fi
  if gcloud secrets describe "$name" >/dev/null 2>&1; then
    printf '%s' "$value" | gcloud secrets versions add "$name" --data-file=-
  else
    printf '%s' "$value" | gcloud secrets create "$name" --data-file=-
  fi
}

create gemini-api-key        "${GEMINI_API_KEY:-}"
create agent-db-url          "${DB_URL:-}"
create agent-db-user         "${DB_USER:-}"
create agent-db-password     "${DB_PASSWORD:-}"
create agent-service-secret  "${KEYCLOAK_CLIENT_SECRET:-agent-service-secret}"
create snapshot-refresh-token "${SNAPSHOT_REFRESH_TOKEN:-$(openssl rand -hex 24)}"
create neon-keycloak-url     "${KC_DB_URL:-}"
create neon-keycloak-user    "${KC_DB_USER:-}"
create neon-keycloak-password "${KC_DB_PASSWORD:-}"
create keycloak-admin-user   "${KC_ADMIN_USER:-admin}"
create keycloak-admin-password "${KC_ADMIN_PASSWORD:-admin}"
echo "Secretos creados/actualizados en $PROJECT_ID"
