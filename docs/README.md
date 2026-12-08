# Documentación del proyecto

Diagramas de la solución en Mermaid (fuente `.mmd`, versionable y editable) con su
documentación en Markdown.

| Archivo | Contenido |
|---|---|
| [`architecture.md`](architecture.md) | Diagrama de arquitectura de software (nivel contexto/contenedores) |
| [`components.md`](components.md) | Diagrama de componentes internos del módulo Quarkus |
| [`diagrams/architecture.mmd`](diagrams/architecture.mmd) | Fuente Mermaid del diagrama de arquitectura |
| [`diagrams/components.mmd`](diagrams/components.mmd) | Fuente Mermaid del diagrama de componentes |
| [`gcp-architecture.md`](gcp-architecture.md) | Arquitectura del despliegue GCP (Cloud Run + GKE), diagrama general y detallado |
| [`diagrams/gcp-architecture.mmd`](diagrams/gcp-architecture.mmd) | Fuente Mermaid del diagrama general de GCP |
| [`diagrams/gcp-architecture-detail.mmd`](diagrams/gcp-architecture-detail.mmd) | Fuente Mermaid del diagrama detallado de GCP |
| [`slides/`](slides/README.md) | Deck de la charla JConf Perú 2026 (`.pptx` + guion + assets) |

## Regenerar las imágenes (PNG/SVG)

Con `mermaid-cli` (se ejecuta una sola vez si no está instalado):

```bash
npx @mermaid-js/mermaid-cli -i docs/diagrams/architecture.mmd -o docs/diagrams/architecture.png
npx @mermaid-js/mermaid-cli -i docs/diagrams/components.mmd -o docs/diagrams/components.png
# SVG
npx @mermaid-js/mermaid-cli -i docs/diagrams/architecture.mmd -o docs/diagrams/architecture.svg
npx @mermaid-js/mermaid-cli -i docs/diagrams/components.mmd -o docs/diagrams/components.svg

# GCP (PNG a escala 2 para insertar en slides)
npx @mermaid-js/mermaid-cli -i docs/diagrams/gcp-architecture.mmd -o docs/diagrams/gcp-architecture.png -s 2
npx @mermaid-js/mermaid-cli -i docs/diagrams/gcp-architecture-detail.mmd -o docs/diagrams/gcp-architecture-detail.png -s 2
npx @mermaid-js/mermaid-cli -i docs/diagrams/gcp-architecture.mmd -o docs/diagrams/gcp-architecture.svg
npx @mermaid-js/mermaid-cli -i docs/diagrams/gcp-architecture-detail.mmd -o docs/diagrams/gcp-architecture-detail.svg
```

Los `.mmd` también se renderizan automáticamente en GitHub y VS Code.
