#!/usr/bin/env bash
# Despliega el plano de datos en GKE (MCP, mcp-gateway interno, Keycloak, demo).
set -euo pipefail

# Independiente del directorio desde donde se invoque: siempre opera en la raíz.
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$ROOT_DIR"

PROJECT_ID="${PROJECT_ID:?Define PROJECT_ID}"
REGION="${REGION:-us-central1}"
ZONE="${ZONE:-us-central1-a}"
AR="${AR_REPO:-jconf}"
TAG="${TAG:-latest}"
IMAGE_PREFIX="${REGION}-docker.pkg.dev/${PROJECT_ID}/${AR}"

gcloud container clusters get-credentials jconf-demo --zone "$ZONE" --project "$PROJECT_ID"

MCP_GW_IP=$(gcloud compute addresses describe mcp-gw-ip --region "$REGION" --project "$PROJECT_ID" --format='value(address)')
KC_IP=$(gcloud compute addresses describe keycloak-ip --region "$REGION" --project "$PROJECT_ID" --format='value(address)')

kubectl create namespace mcp-system --dry-run=client -o yaml | kubectl apply -f -
kubectl create namespace keycloak --dry-run=client -o yaml | kubectl apply -f -
kubectl create namespace apps --dry-run=client -o yaml | kubectl apply -f -

kubectl apply -f k8s/rbac
kubectl apply -f gcp/gke/mcp-read -f gcp/gke/mcp-write
kubectl apply -f k8s/mcp-read/deployment.yaml -f k8s/mcp-read/service.yaml
kubectl apply -f k8s/mcp-write/deployment.yaml -f k8s/mcp-write/service.yaml
# Asegura que los pods tomen el ConfigMap de GCP recién aplicado.
kubectl -n mcp-system rollout restart deploy/k8s-mcp-read deploy/k8s-mcp-write >/dev/null 2>&1 || true

for f in k8s/demo/app-healthy.yaml k8s/demo/app-crashloop.yaml k8s/demo/app-image-error.yaml \
         k8s/demo/app-oom.yaml k8s/demo/app-pending.yaml k8s/demo/demo-scale.yaml; do
  kubectl apply -f "$f"
done

# Secretos de Keycloak desde Secret Manager (sync manual para el bootstrap).
secret_value() { gcloud secrets versions access latest --secret="$1" --project "$PROJECT_ID"; }
kubectl -n keycloak create secret generic neon-keycloak \
  --from-literal=KC_DB_URL="$(secret_value neon-keycloak-url)" \
  --from-literal=KC_DB_USERNAME="$(secret_value neon-keycloak-user)" \
  --from-literal=KC_DB_PASSWORD="$(secret_value neon-keycloak-password)" \
  --dry-run=client -o yaml | kubectl apply -f -
kubectl -n keycloak create secret generic keycloak-admin \
  --from-literal=KC_BOOTSTRAP_ADMIN_USERNAME="$(secret_value keycloak-admin-user)" \
  --from-literal=KC_BOOTSTRAP_ADMIN_PASSWORD="$(secret_value keycloak-admin-password)" \
  --dry-run=client -o yaml | kubectl apply -f -
kubectl -n keycloak create configmap keycloak-realm \
  --from-file=realm-jconf.json=keycloak/realm-jconf.json \
  --dry-run=client -o yaml | kubectl apply -f -

kubectl apply -f gcp/gke/keycloak/deployment.yaml
# Si los secretos cambiaron, reinicia Keycloak para que tome el nuevo env.
kubectl -n keycloak rollout restart deploy/keycloak >/dev/null 2>&1 || true
sed "s#__KEYCLOAK_IP__#${KC_IP}#" gcp/gke/keycloak/service.yaml | kubectl apply -f -

# MCP gateway interno (Application LB regional): única entrada a los MCP.
sed "s#__MCP_GW_IP__#${MCP_GW_IP}#" gcp/gke/mcp-gateway/gateway.yaml | kubectl apply -f -
kubectl apply -f gcp/gke/mcp-gateway/httproute-mcp-read.yaml -f gcp/gke/mcp-gateway/httproute-mcp-write.yaml
kubectl apply -f gcp/gke/mcp-gateway/healthcheck-mcp-read.yaml -f gcp/gke/mcp-gateway/healthcheck-mcp-write.yaml

kubectl -n mcp-system rollout status deploy/k8s-mcp-read --timeout=300s
kubectl -n mcp-system rollout status deploy/k8s-mcp-write --timeout=300s
kubectl -n keycloak rollout status deploy/keycloak --timeout=600s

echo "MCP_GW_IP=$MCP_GW_IP"
echo "KEYCLOAK_IP=$KC_IP"
