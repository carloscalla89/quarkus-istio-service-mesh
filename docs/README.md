# Documentación del proyecto

Diagramas Mermaid **inline** en los Markdown (se renderizan en GitHub y VS Code)
junto a la documentación de cada vista.

| Archivo | Contenido |
|---|---|
| [`architecture.md`](architecture.md) | Arquitectura de software (contexto/contenedores) con los dos gateways y vista de despliegue en Kubernetes (namespaces, sidecars, mTLS, EnvoyFilter) |
| [`components.md`](components.md) | Componentes internos del módulo Quarkus (authN en la malla, `x-jwt-payload`) |
| [`gcp-architecture.md`](gcp-architecture.md) | Arquitectura del despliegue GCP (Cloud Run + GKE), diagrama general y detallado |
| [`presentation-outline.md`](presentation-outline.md) | Guion del talk |
| `JConf-Peru-2026-Agentes-IA-Quarkus.pptx` | Deck de la charla |

## Regenerar imágenes (PNG/SVG)

Los diagramas viven en el propio Markdown; para exportarlos, copia el bloque en un
`.mmd` temporal y usa `mermaid-cli`:

```bash
npx @mermaid-js/mermaid-cli -i diagrama.mmd -o diagrama.png -s 2
```
