# agent-ui

SPA React + Vite que muestra visualmente cómo el agente Quarkus usa el **MCP server**
para leer/operar el clúster de Kubernetes. Pensada para la demo del JConf Perú 2026.

## Qué muestra

- **Login** contra Keycloak (realm `jconf`) con presets `developer`, `operator`, `sre`.
- **Chat** con el agente de lectura (`POST /query`) y el `trace_id` de cada respuesta.
- **Estado del clúster**: badges de los pods demo (`demo=jconf26`) obtenidos
  preguntándole al agente (todo pasa por el MCP).
- **Operaciones** (`POST /operate`) con `confirm` obligatorio; deshabilitado para `developer`.

## Routing (Gateway API)

La SPA habla siempre contra su propio origin; el Gateway de Istio enruta:

| Ruta | Backend |
|---|---|
| `/mitocode/*` | `svc/agent-ai-quarkus` (ns `mcp-system`) |
| `/realms/*` | `svc/keycloak` (ns `keycloak`) |
| `/*` | `svc/agent-ui` (esta SPA) |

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
docker build -t agent-ui:latest .
docker run --rm -p 9090:80 agent-ui:latest   # solo estáticos; el routing es del gateway
```

## Convenciones

- Identificadores en inglés; comentarios, textos de UI y documentación en español.
- Sin librerías de UI: CSS propio en `src/styles.css` (estética terminal).
- Sin tests automáticos: la validación es manual (navegador + colección Postman).
