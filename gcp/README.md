# GCP — demo híbrida (Cloud Run + GKE Standard (zonal))

> **Estado**: pausado. No está desplegado y no se ha validado el `mcp-gateway`
> interno de GKE. La fase 2 lo rediseña replicando la malla de kind (sidecars,
> `RequestAuthentication`/`AuthorizationPolicy`/`PeerAuthentication`) con ASM.
> La fuente de verdad actual es `k8s/` (kind).

Despliegue en Google Cloud del mismo sistema: el **front y el agente** en Cloud
Run (serverless, agente native), el **plano de datos** (MCP servers, Keycloak y
pods de demo) en **GKE Standard (zonal)**, y **Neon** como base de datos (memoria, RAG,
caché y `keycloak-db`).

## Arquitectura

```
Browser ─► Cloud Run front-ui (nginx)
   ├─ /jconfperu ─► Cloud Run agent-ai-quarkus (native, min=0)
   │                 └─ Bearer del usuario ─► mcp-gateway (GKE, IP INTERNA)
   │                                              └─► k8s-mcp-read / k8s-mcp-write (ClusterIP)
   │                                                    └─ ServiceAccount → API server
   └─ /realms   ─► Keycloak (GKE, IP pública) ─► Neon keycloak-db

agent ─► Gemini · Neon conversational (memoria/cache/pgvector) · Secret Manager
Cloud Scheduler (1 min) ─► POST /jconfperu/api/v1/agent-ai-quarkus/internal/snapshot/refresh
```

- **MCP gateway interno**: `Gateway` (GKE Gateway API, `gke-l7-rilb`) con dos
  HTTPRoute (`/mcp/read`, `/mcp/write`). No tiene IP pública: Cloud Run lo alcanza
  por **Direct VPC egress** y los MCP siguen siendo ClusterIP.
- **Validación JWT**: la hace el agente (SmallRye JWT) contra Keycloak; en GCP ya
  no hay validación en el borde ni allowlist por tool (eso se perdió al retirar el
  BFF). Los MCP corren con `cluster_auth_mode="kubeconfig"` y ejecutan con su
  ServiceAccount (`view` / `edit`). **Variante passthrough** en `gke/passthrough/`
  para llevar la identidad del usuario hasta el API server.
- **Snapshot**: poller in-cluster + Cloud Scheduler que llama al endpoint interno
  cuando el agente está a 0 instancias.
- **Secretos**: Secret Manager (Cloud Run los referencia directo; GKE los recibe
  del bootstrap/sync).
- Región: `us-central1` en todo.

## Estructura

```
gcp/
├── gke/
│   ├── mcp-read/configmap.yaml      # kubeconfig (SA)
│   ├── mcp-write/configmap.yaml
│   ├── mcp-gateway/                 # Gateway interno + HTTPRoute + HealthCheckPolicy
│   ├── keycloak/{deployment,service,secret.example}.yaml
│   └── passthrough/                 # overlay identity→API server
├── scripts/
│   ├── 00-bootstrap.sh              # APIs, AR, clúster, IPs (una vez)
│   ├── 01-secrets.sh                # Secret Manager (una vez)
│   ├── build-push-images.sh         # native agent + front-ui → Artifact Registry
│   ├── 02-deploy-gke.sh             # namespaces, RBAC, MCP, mcp-gateway, Keycloak, demo
│   ├── 03-deploy-cloudrun.sh        # delega en gcp/cloudrun/deploy.sh (SKIP_BUILD=1)
│   ├── 04-scheduler.sh              # snapshot-refresh cada minuto
│   ├── 05-smoke.sh                  # validación E2E
│   ├── deploy-all.sh                # build + 02..05
│   └── 99-destroy.sh                # borra TODO lo de GCP (con confirmación)
├── cloudrun/                        # config Cloud Run del front y del agente
│   ├── front-ui/{Dockerfile,nginx.conf.template,service.yaml}
│   ├── agent/service.yaml
│   ├── deploy.sh                    # render + services replace + IAM + URLs
│   └── README.md
└── README.md
```

## Prerrequisitos

- `gcloud` autenticado y `PROJECT_ID` con billing.
- Java 21 + Maven y Docker (build native local y push a Artifact Registry).
- Un **dominio no es necesario**: se usan IPs estáticas (`mcp-gw-ip` **interna**
  para el gateway MCP, `keycloak-ip` pública). El issuer queda
  `http://keycloak.keycloak.svc...`; en producción usar HTTPS + dominio.

## 1. Bootstrap (manual, una vez)

```bash
export PROJECT_ID=...
bash gcp/scripts/00-bootstrap.sh     # APIs, AR, Standard zonal (us-central1-a), IPs
bash gcp/scripts/01-secrets.sh       # Secret Manager (pide valores)
#   GEMINI_API_KEY, DB_URL/DB_USER/DB_PASSWORD (Neon conversational),
#   KC_DB_URL (Neon keycloak-db), KC_ADMIN_*, SNAPSHOT_REFRESH_TOKEN
```

`00-bootstrap` deja listos las APIs (incluida Cloud Scheduler), el repositorio de
Artifact Registry, el clúster Standard zonal, las IPs estáticas y el permiso de
Secret Manager para el runtime de Cloud Run.

## 2. Construir y publicar imágenes

```bash
export PROJECT_ID=... REGION=us-central1
bash gcp/scripts/build-push-images.sh

# Reconstruir solo una imagen o versionar:
TAG=v1 ONLY=ui bash gcp/scripts/build-push-images.sh
```

Compila `agent-ai-quarkus` en native (Docker) y construye `front-ui`
(React + nginx, `gcp/cloudrun/front-ui/Dockerfile`); publica las 2 en
`$REGION-docker.pkg.dev/$PROJECT_ID/jconf`. El `TAG` debe ser el mismo en el
build y en el despliegue (por defecto `latest`).

## 3. Despliegue

```bash
bash gcp/scripts/deploy-all.sh       # build + GKE + Cloud Run + scheduler + smoke

# Iterar solo las apps (sin tocar GKE):
SKIP_GKE=1 bash gcp/scripts/deploy-all.sh

# Desplegar imágenes ya publicadas (sin recompilar):
SKIP_BUILD=1 bash gcp/scripts/deploy-all.sh
```

> El servicio Cloud Run del front se llama **`front-ui`** (antes `k8s-ui`). Su
> despliegue declarativo y su build viven en [`cloudrun/`](cloudrun/) (ver
> [`cloudrun/README.md`](cloudrun/README.md)):
> `PROJECT_ID=... bash gcp/cloudrun/deploy.sh`. Al cambiar el nombre su URL pública
> cambia; Keycloak valida el `Origin` del navegador y el proxy nginx de `/realms` lo
> reescribe (ver troubleshooting más abajo). Si existía `k8s-ui` o `agent-ui`
> desplegado, bórralo con `gcloud run services delete`.

O paso a paso (si ya publicaste las imágenes con `SKIP_BUILD=1` o a mano):

```bash
bash gcp/scripts/02-deploy-gke.sh       # namespaces, RBAC, MCP, mcp-gateway, Keycloak, demo
bash gcp/scripts/03-deploy-cloudrun.sh  # agente native + front-ui (config en gcp/cloudrun/)
bash gcp/scripts/04-scheduler.sh        # snapshot-refresh cada minuto
bash gcp/scripts/05-smoke.sh            # UI/KC 200, MCP gw interno, /query MISS→HIT, /knowledge
```

> **Sin GitHub Actions**: el despliegue es 100% scripts (`gcp/scripts`). No se
> necesita Workload Identity Federation ni una service account de CI.

## Keycloak y Neon

- El realm `jconf` se importa al arrancar (`--import-realm` desde el ConfigMap).
- `KC_DB_URL` apunta a `keycloak-db` en Neon; el schema lo crea Keycloak.
- `KC_HOSTNAME` es la URL **interna** → el `iss` coincide con el `JWT_ISSUER`
  del agente; el navegador usa el LB público (`/realms` vía proxy del front).
- El realm incluye el cliente `agent-service` (client_credentials, rol
  `developer`) para el poller y el mapper de audience `kubernetes` (passthrough).
- El **Service interno** de Keycloak expone `port: 80` → `targetPort: 8080`
  (el LB público usa la IP estática). El agente pide el JWKS a
  `http://keycloak.keycloak.svc.cluster.local/realms/jconf/protocol/openid-connect/certs`
  (puerto 80); el `iss` del token sigue siendo el de `KC_HOSTNAME` (`:8080`).

## Passthrough (opcional)

`gke/passthrough/` activa la identidad del usuario hasta el API server (OIDC de
GKE confiando en Keycloak). Sigue su `README.md`; con el **Standard zonal** el
OIDC legacy queda soportado (verifica que el clúster alcance el issuer interno).

## Limpieza / destruir todo

Script único, idempotente y con confirmación. Borra Cloud Run, Scheduler, GKE,
IPs estáticas, Artifact Registry (imágenes incluidas) y los secretos de la demo:

```bash
# interactivo (pide escribir 'destroy')
PROJECT_ID=mi-proyecto bash gcp/scripts/99-destroy.sh

# desatendido (CI)
PROJECT_ID=mi-proyecto CONFIRM=destroy bash gcp/scripts/99-destroy.sh
```

Variables opcionales: `REGION` (us-central1), `ZONE` (us-central1-a),
`AR_REPO` (jconf), `CLUSTER_NAME` (jconf-demo), `SCHED_JOB` (snapshot-refresh).

Qué **no** borra (a propósito):

- **Neon**: las bases `conversational` (agente) y `keycloak-db` se eliminan desde
  la consola de Neon; son externas a GCP.
- **IAM**: el binding del service account de Compute con `secretAccessor` queda
  igual, por si otros servicios del proyecto lo usan.
- **APIs habilitadas**: no se deshabilitan para no romper otros despliegues.

La versión manual (si solo quieres borrar una parte) sigue siendo válida:

```bash
gcloud run services delete front-ui --region us-central1 --quiet
gcloud run services delete agent-ai-quarkus --region us-central1 --quiet
gcloud container clusters delete jconf-demo --zone us-central1-a --quiet
gcloud compute addresses delete mcp-gw-ip --region us-central1 --quiet
gcloud compute addresses delete keycloak-ip --region us-central1 --quiet
```

## Notas

- El front (Cloud Run) y el agente comparten origin gracias al proxy nginx, sin CORS.
- El agente no tiene permisos de Kubernetes: solo habla con el `mcp-gateway`
  interno, y son los MCP los que ejecutan con su ServiceAccount.
- Coste: Standard zonal (control plane sin coste para el primer clúster) + 2 nodos e2-medium + Cloud Run min=0;
  `front-ui` con min=1 para latencia de demo.

## Troubleshooting (encontrado en el despliegue real)

| Síntoma | Causa | Fix |
|---|---|---|
| `cluster_auth_mode "kubeconfig" is not compatible with require_oauth=true` y el MCP imprime el help | El server MCP no permite OAuth + SA compartida | `require_oauth=false` en los MCP; la entrada se controla con el `mcp-gateway` interno |
| Keycloak en `CrashLoopBackOff` / `KC_DB_URL` vacío | Secretos `neon-keycloak-*` creados sin valores | Re-ejecutar `01-secrets.sh` con env; `02` recrea el Secret y reinicia el pod |
| Keycloak reinicia durante el arranque | El build/augmentation tarda > `livenessProbe` | `startupProbe` (TCP 8080, 30×10s) y liveness sin `initialDelay` |
| Agente con token se cuelga y el poller da `TimeoutException` | El Service de Keycloak en GKE escucha en **80**, no 8080 | JWKS del agente sin `:8080` (el `iss` no cambia) |
| `POST /internal/snapshot/refresh` → 404 | Faltaba el `root-path` en la URI del scheduler | `…/jconfperu/api/v1/agent-ai-quarkus/internal/snapshot/refresh` |
| `Agent sin traceparent -> 401` en Cloud Run | GFE **inyecta** su propio `traceparent` | Esperado; el 400 se valida contra kind/GKE directo |
| `ImagePullBackOff` del agente/UI | Imágenes no publicadas en Artifact Registry | Build/push de las imágenes (ver arriba) |
| `PORT` reservado al desplegar la UI | Cloud Run inyecta `PORT` | No pasar `PORT` en `--set-env-vars` |
| Login en la UI → `403 {"error":"Invalid origin"}` | Keycloak (hostname v2) valida el `Origin` del navegador (`https://front-ui…`) | El proxy nginx de `/realms/` reescribe `Origin` a `${KEYCLOAK_URL}` (host público de Keycloak) |
