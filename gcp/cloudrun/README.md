# gcp/cloudrun — despliegue del plano Cloud Run

Configuración completa para desplegar en **Cloud Run** la aplicación front
(`front-ui`, SPA React + nginx) y su backend (`agent-ai-quarkus`). La UI ya **no**
vive en el clúster de kind ni en GKE: su casa es esta carpeta.

## Estructura

```
gcp/cloudrun/
├── front-ui/
│   ├── Dockerfile             # node build + nginx; contexto = raíz del repo
│   ├── nginx.conf.template    # proxy same-origin: /jconfperu → agente, /realms → Keycloak
│   └── service.yaml           # Cloud Run declarativo (front-ui): min=1, 256Mi, healthz
├── agent/
│   └── service.yaml           # Cloud Run declarativo (agent-ai-quarkus native, min=0, VPC egress)
├── deploy.sh                  # renderiza las plantillas + replace + IAM + URLs
└── README.md
```

## Flujo

```
Browser ─► Cloud Run front-ui (nginx, same-origin)
              ├─ /jconfperu/* ─► Cloud Run agent-ai-quarkus ─► mcp-gateway (GKE interno)
              └─ /realms/*    ─► Keycloak (IP pública de GKE)
```

- **Same-origin sin CORS**: el navegador siempre habla con la URL de `front-ui`; el
  nginx hace de proxy a `AGENT_URL` y `KEYCLOAK_URL`. Para Keycloak reescribe el
  header `Origin` al upstream (`hostname v2` valida el `Origin`).
- **Login**: password grant contra `/realms/jconf/protocol/openid-connect/token`; el
  realm `jconf` no necesita redirect URIs ni cambios.
- **`PORT`**: Cloud Run lo inyecta en el contenedor; **no** lo pases en las env vars.

## Desplegar

Prerrequisitos: `00-bootstrap.sh` y `01-secrets.sh` ejecutados (Artifact Registry,
IPs `mcp-gw-ip` / `keycloak-ip` y Secret Manager), `gcloud` autenticado y Docker.
La imagen del **agente** (`agent-ai-quarkus`) debe estar ya publicada
(`gcp/scripts/build-push-images.sh ONLY=agent` o el build native a mano); `front-ui`
la construye y publica `deploy.sh`.

```bash
# desde la raíz del repo
PROJECT_ID=mi-proyecto bash gcp/cloudrun/deploy.sh

# sin reconstruir front-ui (usa la imagen ya publicada con ese TAG)
PROJECT_ID=mi-proyecto SKIP_BUILD=1 TAG=v1 bash gcp/cloudrun/deploy.sh
```

`deploy.sh`:

1. Construye y publica `front-ui`:
   `docker build -f gcp/cloudrun/front-ui/Dockerfile -t <REGION>-docker.pkg.dev/<PROJECT>/<AR>/front-ui:<TAG> .`
2. Renderiza `agent/service.yaml` (sustituye `@REGION@`, `@IMAGE@`, `@MCP_GW_IP@`,
   `@KC_IP@`) y ejecuta `gcloud run services replace` + binding `allUsers → run.invoker`.
3. Renderiza `front-ui/service.yaml` (`@IMAGE@`, `@AGENT_URL@` sacado del servicio ya
   desplegado, `@KEYCLOAK_URL@`) y ejecuta `gcloud run services replace` + IAM.
4. Imprime `AGENT_URL` y `UI_URL`.

> Si existía el servicio antiguo `k8s-ui`, bórralo una vez:
> `gcloud run services delete k8s-ui --region us-central1 --quiet`.
> La URL pública cambia al renombrar a `front-ui`; como la SPA es same-origin no hay
> que tocar Keycloak ni el realm.

## Integración con el resto de scripts

- `gcp/scripts/build-push-images.sh` publica `agent-ai-quarkus` y `front-ui`
  (Dockerfile de esta carpeta).
- `gcp/scripts/03-deploy-cloudrun.sh` delega aquí con `SKIP_BUILD=1`.
- `gcp/scripts/04-scheduler.sh`, `05-smoke.sh`, `deploy-all.sh` y `99-destroy.sh`
  usan el servicio `front-ui`.

## Troubleshooting

| Síntoma | Causa | Fix |
|---|---|---|
| `PORT` reservado / confuso | Cloud Run inyecta `PORT` | No definir `PORT` en `service.yaml` |
| Login → `403 {"error":"Invalid origin"}` | Keycloak valida el `Origin` del navegador | `nginx.conf.template` reescribe `Origin` a `${KEYCLOAK_URL}` |
| `503` en `/jconfperu` | `AGENT_URL` vacío/incorrecto | Re-renderizar el servicio (lo hace `deploy.sh`) |
| Push 403 a Artifact Registry | Docker sin credenciales de la región | `gcloud auth configure-docker <REGION>-docker.pkg.dev` |
