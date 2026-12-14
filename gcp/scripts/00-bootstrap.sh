#!/usr/bin/env bash
# Bootstrap GCP: APIs, Artifact Registry, cluster Standard zonal e IPs estáticas.
set -euo pipefail
PROJECT_ID="${PROJECT_ID:?Define PROJECT_ID}"
REGION="${REGION:-us-central1}"
ZONE="${ZONE:-us-central1-a}"
AR="${AR_REPO:-jconf}"

gcloud config set project "$PROJECT_ID"
gcloud services enable \
  container.googleapis.com run.googleapis.com artifactregistry.googleapis.com \
  secretmanager.googleapis.com compute.googleapis.com iam.googleapis.com \
  cloudscheduler.googleapis.com

gcloud artifacts repositories describe "$AR" --location="$REGION" >/dev/null 2>&1 \
  || gcloud artifacts repositories create "$AR" --repository-format=docker --location="$REGION"

# Standard zonal (el control plane zonal no se cobra para el primer clúster).
gcloud container clusters describe jconf-demo --zone="$ZONE" >/dev/null 2>&1 \
  || gcloud container clusters create jconf-demo \
       --zone="$ZONE" \
       --num-nodes 2 \
       --machine-type e2-medium \
       --disk-size 20 \
       --enable-autoscaling --min-nodes 1 --max-nodes 4 \
       --release-channel regular

# Gateway API en GKE (CRDs + controlador) para el mcp-gateway interno (gke-l7-rilb).
gcloud container clusters update jconf-demo --zone="$ZONE" --gateway-api=standard >/dev/null

gcloud compute addresses describe mcp-gw-ip --region="$REGION" >/dev/null 2>&1 \
  || gcloud compute addresses create mcp-gw-ip --region="$REGION" \
       --subnet=default --purpose=SHARED_LOADBALANCER_VIP
gcloud compute addresses describe keycloak-ip --region="$REGION" >/dev/null 2>&1 \
  || gcloud compute addresses create keycloak-ip --region="$REGION"

# El runtime de Cloud Run (SA por defecto de Compute) necesita leer los secretos
# referenciados con --set-secrets.
PROJECT_NUMBER=$(gcloud projects describe "$PROJECT_ID" --format='value(projectNumber)')
COMPUTE_SA="${PROJECT_NUMBER}-compute@developer.gserviceaccount.com"
gcloud projects add-iam-policy-binding "$PROJECT_ID" \
  --member="serviceAccount:${COMPUTE_SA}" \
  --role="roles/secretmanager.secretAccessor" --condition=None >/dev/null

echo "MCP_GW_IP=$(gcloud compute addresses describe mcp-gw-ip --region="$REGION" --format='value(address)')"
echo "KEYCLOAK_IP=$(gcloud compute addresses describe keycloak-ip --region="$REGION" --format='value(address)')"
