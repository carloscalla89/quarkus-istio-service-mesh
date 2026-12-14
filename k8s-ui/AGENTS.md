# k8s-ui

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

## Routing (Gateway API)

La SPA habla siempre contra su propio origin; el Gateway de Istio enruta:

| Ruta | Backend |
|---|---|
| `/jconfperu/*` | `svc/agent-ai-quarkus` (ns `experience-interface`) |
| `/realms/*` | `svc/keycloak` (ns `keycloak`) |
| `/*` | `svc/k8s-ui` (esta SPA) |

## Desarrollo local

```bash
npm install
npm run dev        # http://localhost:5173 (proxy a localhost:9090 por vite.config.ts)
```

Requiere el port-forward del Gateway en `localhost:9090`:

```bash
../k8s/scripts/port-forward-gateway.sh
```

## Build de producción / contenedor

```bash
npm run build
docker build -t k8s-ui:latest .
docker run --rm -p 9090:80 k8s-ui:latest   # solo estáticos; el routing es del gateway
```

## Convenciones

- Identificadores en inglés; comentarios, textos de UI y documentación en español.
- Sin librerías de UI: CSS propio en `src/styles.css` (estética terminal).
- Sin tests automáticos: la validación es manual (navegador + colección Postman).
