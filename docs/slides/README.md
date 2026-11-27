# Slides — De Microservicios a Agentes de IA (JConf Perú 2026)

Deck de 30 slides para la charla, con branding de JConf Perú 2026, formato 16:9,
fondo navy, tipografía grande y poco texto. Los diagramas son PNG propios
(generados con Pillow) para que no dependan de ninguna herramienta externa.

| Archivo | Qué es |
|---|---|
| `JConf-Peru-2026-Agentes-IA-Quarkus.pptx` | El deck. Se importa a Google Slides. |
| `JConf-Peru-2026-Agentes-IA-Quarkus.pdf` | Respaldo para presentar sin conectividad. |
| `script.md` | Guion del orador, tiempos y guion de demo. |
| `assets/` | Diagramas, íconos y mascota usados en el deck. |
| `tools/gen_assets.py` | Genera todos los PNG de `assets/`. |
| `tools/build_deck.py` | Genera el `.pptx` a partir de los PNG. |

## Cómo pasarlo a Google Slides

1. Sube `JConf-Peru-2026-Agentes-IA-Quarkus.pptx` a Google Drive.
2. Clic derecho → **Abrir con → Google Slides**.
3. En Google Slides: **Archivo → Guardar como Presentación de Google**.

El `.pptx` ya trae los PNG embebidos: la conversión no pierde diagramas. Solo
revisa que se hayan aplicado las fuentes (ver más abajo).

## Sistema de diseño

Paleta tomada del sitio oficial `jconfperu.com`:

| Token | Hex | Uso |
|---|---|---|
| Navy | `#0B0F28` | Fondo de todas las slides |
| Rojo JConf | `#DD0A37` | Acentos, títulos de sección, énfasis |
| Naranja | `#F89820` | Acento secundario, "lo nuevo" |
| Teal | `#60D6BE` | Acento terciario (lectura / permitido) |
| Blanco / gris | `#FFFFFF` / `#A4AECC` | Texto y texto secundario |

Tipografía (disponibles en Google Fonts, por eso se ven igual en Slides):

- **Montserrat Bold** — títulos (40–52 pt; portada 52, "DEMO" 150).
- **Inter** — cuerpo (20–28 pt mínimo).
- **Roboto Mono** — código (21–26 pt).

Reglas: máximo 3 líneas por slide, una idea por slide, el detalle va en las
notas del orador (`script.md`).

## Regenerar

```bash
cd docs/slides
python tools/gen_assets.py     # reconstruye assets/*.png
python tools/build_deck.py     # reconstruye el .pptx
```

Requisitos: Python 3 con `python-pptx` y `Pillow`.

El PDF de respaldo se exporta con PowerPoint (o se descarga desde Google Slides):

```powershell
$app = New-Object -ComObject PowerPoint.Application
$pres = $app.Presentations.Open('docs\slides\JConf-Peru-2026-Agentes-IA-Quarkus.pptx', $true, $false, $false)
$pres.SaveAs('docs\slides\JConf-Peru-2026-Agentes-IA-Quarkus.pdf', 32)
$pres.Close(); $app.Quit()
```

## Personalizar antes de presentar

- **Slide 01**: reemplazar `Ponente · @usuario` por nombre y red social.
- **Slide 02**: los tiempos asumen 45 min; ajustar si la charla es de 60.
- Si el evento entrega un template oficial, se puede cambiar el fondo y el logo
  tocando `NAVY` y los `pic(...)` en `tools/build_deck.py`.

## Créditos de marca

El isotipo/mascota de JConf Perú proviene de `jconfperu.com` (`og-cover.png` y
`apple-touch-icon.png`) y se usa únicamente con fines de difusión del evento.
