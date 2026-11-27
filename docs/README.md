# Documentación del proyecto

Diagramas de la solución en Mermaid (fuente `.mmd`, versionable y editable) con su
documentación en Markdown.

| Archivo | Contenido |
|---|---|
| [`architecture.md`](architecture.md) | Diagrama de arquitectura de software (nivel contexto/contenedores) |
| [`components.md`](components.md) | Diagrama de componentes internos del módulo Quarkus |
| [`diagrams/architecture.mmd`](diagrams/architecture.mmd) | Fuente Mermaid del diagrama de arquitectura |
| [`diagrams/components.mmd`](diagrams/components.mmd) | Fuente Mermaid del diagrama de componentes |
| [`slides/`](slides/README.md) | Deck de la charla JConf Perú 2026 (`.pptx` + guion + assets) |

## Regenerar las imágenes (PNG/SVG)

Con `mermaid-cli` (se ejecuta una sola vez si no está instalado):

```bash
npx @mermaid-js/mermaid-cli -i docs/diagrams/architecture.mmd -o docs/diagrams/architecture.png
npx @mermaid-js/mermaid-cli -i docs/diagrams/components.mmd -o docs/diagrams/components.png
# SVG
npx @mermaid-js/mermaid-cli -i docs/diagrams/architecture.mmd -o docs/diagrams/architecture.svg
npx @mermaid-js/mermaid-cli -i docs/diagrams/components.mmd -o docs/diagrams/components.svg
```

Los `.mmd` también se renderizan automáticamente en GitHub y VS Code.
