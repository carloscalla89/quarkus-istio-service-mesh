#!/usr/bin/env bash
# Destruye TODOS los recursos GCP de la demo (no toca Neon ni Keycloak).
#
# Uso interactivo (pide confirmación):
#   PROJECT_ID=mi-proyecto bash gcp/scripts/99-destroy.sh
#
# Uso desatendido (CI):
#   PROJECT_ID=mi-proyecto CONFIRM=destroy bash gcp/scripts/99-destroy.sh
#
# Orden: Cloud Run -> Scheduler -> GKE -> IPs estáticas -> Artifact Registry -> secretos.
# El cluster se borra antes que las IPs para liberar los forwarding rules del LB.
#
# Ensayo (no borra nada, solo lista lo que haría):
#   PROJECT_ID=mi-proyecto CONFIRM=destroy DRY_RUN=1 bash gcp/scripts/99-destroy.sh
set -euo pipefail

PROJECT_ID="${PROJECT_ID:?Define PROJECT_ID}"
REGION="${REGION:-us-central1}"
ZONE="${ZONE:-us-central1-a}"
AR="${AR_REPO:-jconf}"
CLUSTER="${CLUSTER_NAME:-jconf-demo}"
SCHED_JOB="${SCHED_JOB:-snapshot-refresh}"
SERVICES=(front-ui agent-ai-quarkus)
IPS=(mcp-gw-ip keycloak-ip)
SECRETS=(
  gemini-api-key
  agent-db-url
  agent-db-user
  agent-db-password
  agent-service-secret
  snapshot-refresh-token
  neon-keycloak-url
  neon-keycloak-user
  neon-keycloak-password
  keycloak-admin-user
  keycloak-admin-password
)

command -v gcloud >/dev/null 2>&1 || { echo "Falta 'gcloud' en el PATH"; exit 1; }

echo "Proyecto : $PROJECT_ID"
echo "Región   : $REGION (zona $ZONE)"
echo "Se borrará: Cloud Run ${SERVICES[*]} · Scheduler $SCHED_JOB · GKE $CLUSTER"
echo "            IPs ${IPS[*]} · Artifact Registry $AR · ${#SECRETS[@]} secretos"
echo

if [[ "${CONFIRM:-}" != "destroy" ]]; then
  read -r -p "Escribe 'destroy' para confirmar: " answer
  [[ "$answer" == "destroy" ]] || { echo "Cancelado."; exit 1; }
fi

exists() { "$@" >/dev/null 2>&1; }

# DRY_RUN=1 imprime lo que haría, sin borrar nada.
del() {
  if [[ "${DRY_RUN:-}" == "1" ]]; then
    echo "    [dry-run] $*"
  else
    "$@"
  fi
}

echo "==> Cloud Run"
for svc in "${SERVICES[@]}"; do
  if exists gcloud run services describe "$svc" --region "$REGION" --project "$PROJECT_ID"; then
    echo "  - $svc"
    del gcloud run services delete "$svc" --region "$REGION" --project "$PROJECT_ID" --quiet
  else
    echo "  - $svc (no existe)"
  fi
done

echo "==> Cloud Scheduler"
if exists gcloud scheduler jobs describe "$SCHED_JOB" --location "$REGION" --project "$PROJECT_ID"; then
  echo "  - $SCHED_JOB"
  del gcloud scheduler jobs delete "$SCHED_JOB" --location "$REGION" --project "$PROJECT_ID" --quiet
else
  echo "  - $SCHED_JOB (no existe)"
fi

echo "==> GKE (puede tardar varios minutos)"
if exists gcloud container clusters describe "$CLUSTER" --zone "$ZONE" --project "$PROJECT_ID"; then
  echo "  - $CLUSTER"
  del gcloud container clusters delete "$CLUSTER" --zone "$ZONE" --project "$PROJECT_ID" --quiet
  # Limpieza del contexto local de kubectl (best effort).
  CTX="gke_${PROJECT_ID}_${ZONE}_${CLUSTER}"
  kubectl config delete-context "$CTX" >/dev/null 2>&1 || true
  kubectl config delete-cluster "$CTX" >/dev/null 2>&1 || true
  kubectl config unset "users.${CTX}" >/dev/null 2>&1 || true
else
  echo "  - $CLUSTER (no existe)"
fi

echo "==> IPs estáticas regionales"
for ip in "${IPS[@]}"; do
  if exists gcloud compute addresses describe "$ip" --region "$REGION" --project "$PROJECT_ID"; then
    echo "  - $ip"
    del gcloud compute addresses delete "$ip" --region "$REGION" --project "$PROJECT_ID" --quiet
  else
    echo "  - $ip (no existe)"
  fi
done

echo "==> Artifact Registry"
if exists gcloud artifacts repositories describe "$AR" --location "$REGION" --project "$PROJECT_ID"; then
  echo "  - $AR (incluye las imágenes)"
  del gcloud artifacts repositories delete "$AR" --location "$REGION" --project "$PROJECT_ID" --quiet
else
  echo "  - $AR (no existe)"
fi

echo "==> Secret Manager"
for name in "${SECRETS[@]}"; do
  if exists gcloud secrets describe "$name" --project "$PROJECT_ID"; then
    echo "  - $name"
    del gcloud secrets delete "$name" --project "$PROJECT_ID" --quiet
  else
    echo "  - $name (no existe)"
  fi
done

if [[ "${DRY_RUN:-}" == "1" ]]; then
  echo "Dry-run: no se borró nada."
else
  echo "Listo. Recursos GCP de la demo eliminados."
fi

cat <<EOF


Queda fuera de GCP (bórralo aparte si ya no lo necesitas):
  - Neon: las bases 'conversational' (agente) y 'keycloak-db' desde la consola de Neon.
  - IAM: el binding del service account de Compute con secretAccessor se deja intacto.
  - APIs habilitadas: no se deshabilitan (podrían usarlas otros servicios del proyecto).
EOF
