# front-ui

SPA React + Vite que muestra visualmente cómo el agente Quarkus usa el **MCP server**
para leer/operar el clúster de Kubernetes. Pensada para la demo del JConf Perú 2026.

## Qué muestra

- **Login** contra Keycloak (realm `jconf`) con presets `developer`, `operator`, `sre`.
- **Una sola pantalla** con el chat del agente y un **selector de modo**:
  - `Clúster (MCP+BD)` → `POST /query` (estado vivo + snapshot).
  - `Conocimiento (RAG)` → `POST /knowledge` (8 documentos en pgvector).
- Una **única ventana de resultado**; cada consulta reemplaza la anterior.
- Badge **entrada / salida / total** de tokens arriba de la respuesta (verde =
  desde memoria/caché, ámbar = llamada al LLM) y total de sesión en el header.
- Panel de **escritura** (`/operate`) solo para roles `operator`/`sre`.

## Routing (same-origin)

La SPA habla siempre contra su propio origin. En Cloud Run el nginx del contenedor
(`gcp/cloudrun/front-ui/nginx.conf.template`) hace de proxy same-origin:

| Ruta | Backend |
|---|---|
| `/jconfperu/*` | `${AGENT_URL}` (servicio Cloud Run del agente) |
| `/realms/*` | `${KEYCLOAK_URL}` (Keycloak, reescribe `Origin`) |
| `/*` | esta SPA (estáticos) |

En kind no hay frontend en el clúster: el borde es el Gateway API
`k8s/infra-gateway/` (ns `istio-ingress-infra`), que expone `/jconfperu` → agente y
`/realms` → Keycloak en `localhost:9090`.

## Desarrollo local

```bash
npm install
npm run dev        # http://localhost:5173 (proxy a localhost:9090 por vite.config.ts)
```

Requiere el port-forward del `infra-gateway` en `localhost:9090`:

```bash
../k8s/scripts/port-forward-gateway.sh
```

## Build de producción (Cloud Run)

La configuración de build y despliegue vive en `gcp/cloudrun/`:

```bash
# desde la raíz del repo
bash gcp/cloudrun/deploy.sh        # build + push de front-ui + gcloud run services replace
```

## Convenciones

- Identificadores en inglés; comentarios, textos de UI y documentación en español.
- Sin librerías de UI: CSS propio en `src/styles.css` (estética terminal).
- Sin tests automáticos: la validación es manual (navegador + colección Postman).
