# Construye el deck de la charla "De Microservicios a Agentes de IA" para JConf Perú 2026.
# Formato 16:9, fondo navy, títulos grandes y muy poco texto. Se importa a Google Slides.
import os

from pptx import Presentation
from pptx.dml.color import RGBColor
from pptx.enum.shapes import MSO_SHAPE
from pptx.enum.text import MSO_ANCHOR, PP_ALIGN
from pptx.util import Emu, Inches, Pt
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, ".."))
ASSETS = os.path.join(ROOT, "assets")
OUT = os.path.join(ROOT, "JConf-Peru-2026-Agentes-IA-Quarkus.pptx")

NAVY = RGBColor(0x0B, 0x0F, 0x28)
NAVY_2 = RGBColor(0x14, 0x1A, 0x3A)
CARD = RGBColor(0x18, 0x1F, 0x42)
CARD_2 = RGBColor(0x21, 0x2A, 0x58)
EDGE = RGBColor(0x42, 0x4E, 0x7C)
RED = RGBColor(0xDD, 0x0A, 0x37)
ORANGE = RGBColor(0xF8, 0x98, 0x20)
TEAL = RGBColor(0x60, 0xD6, 0xBE)
WHITE = RGBColor(0xFF, 0xFF, 0xFF)
MUT = RGBColor(0xA4, 0xAE, 0xCC)
DIM = RGBColor(0x6E, 0x78, 0x9A)
PINK = RGBColor(0xFF, 0x6B, 0x8D)

HEAD = "Montserrat"
BODY = "Inter"
MONO = "Roboto Mono"

W, H = 13.333, 7.5
M = 0.75

prs = Presentation()
prs.slide_width = Inches(W)
prs.slide_height = Inches(H)
BLANK = prs.slide_layouts[6]

_page = {"n": 0}


def slide(dark=True):
    s = prs.slides.add_slide(BLANK)
    bg = s.shapes.add_shape(MSO_SHAPE.RECTANGLE, 0, 0, prs.slide_width, prs.slide_height)
    bg.fill.solid()
    bg.fill.fore_color.rgb = NAVY
    bg.line.fill.background()
    bg.shadow.inherit = False
    _page["n"] += 1
    return s


def tb(s, x, y, w, h, text, size=28, color=WHITE, bold=False, font=BODY,
       align=PP_ALIGN.LEFT, anchor=MSO_ANCHOR.TOP, ls=1.0, after=0, spc=0, italic=False):
    box = s.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h))
    tf = box.text_frame
    tf.word_wrap = True
    tf.margin_left = 0
    tf.margin_right = 0
    tf.margin_top = 0
    tf.margin_bottom = 0
    tf.vertical_anchor = anchor
    lines = text.split("\n")
    for i, line in enumerate(lines):
        p = tf.paragraphs[0] if i == 0 else tf.add_paragraph()
        p.alignment = align
        p.line_spacing = ls
        p.space_after = Pt(after)
        r = p.add_run()
        r.text = line
        r.font.size = Pt(size)
        r.font.bold = bold
        r.font.italic = italic
        r.font.name = font
        r.font.color.rgb = color
        if spc:
            r.font._rPr.set("spc", str(int(spc * 100)))
    return box


def kicker(s, text, color=ORANGE):
    tb(s, M, 0.42, 11.8, 0.3, text.upper(), 14, color, True, HEAD, spc=2.2)


def title(s, text, size=40, y=0.75, color=WHITE, w=11.8, align=PP_ALIGN.LEFT, x=M):
    tb(s, x, y, w, 0.95, text, size, color, True, HEAD, align, ls=1.0)


def rule(s, y=1.68, x=M, color=RED):
    r = s.shapes.add_shape(MSO_SHAPE.RECTANGLE, Inches(x), Inches(y), Inches(0.85), Inches(0.055))
    r.fill.solid()
    r.fill.fore_color.rgb = color
    r.line.fill.background()
    r.shadow.inherit = False


def footer(s, label="JConf Perú 2026"):
    tb(s, M, 7.08, 7.0, 0.25, label, 9, DIM, False, BODY)
    tb(s, W - 1.4, 7.08, 0.65, 0.25, f"{_page['n']:02d}", 9, DIM, False, BODY, PP_ALIGN.RIGHT)


def notes(s, text):
    s.notes_slide.notes_text_frame.text = text


def pic(s, name, x, y, w, h, contain=True):
    path = os.path.join(ASSETS, name)
    iw, ih = Image.open(path).size
    if contain:
        r = min(w / iw, h / ih)
        nw, nh = iw * r, ih * r
        x += (w - nw) / 2
        y += (h - nh) / 2
        w, h = nw, nh
    return s.shapes.add_picture(path, Inches(x), Inches(y), Inches(w), Inches(h))


def card(s, x, y, w, h, fill=CARD, line=EDGE, radius=0.18, width=1.25):
    sh = s.shapes.add_shape(MSO_SHAPE.ROUNDED_RECTANGLE, Inches(x), Inches(y), Inches(w), Inches(h))
    sh.adjustments[0] = radius
    sh.fill.solid()
    sh.fill.fore_color.rgb = fill
    sh.line.color.rgb = line
    sh.line.width = Pt(width)
    sh.shadow.inherit = False
    return sh


def chip(s, x, y, w, h, text, color=ORANGE, size=16):
    card(s, x, y, w, h, CARD, color, radius=0.5, width=1.25)
    tb(s, x, y, w, h, text, size, color, True, BODY, PP_ALIGN.CENTER, MSO_ANCHOR.MIDDLE)


def section(num, name, sub, icon, color=RED):
    s = slide()
    tb(s, M, 1.55, 4.2, 2.4, num, 120, color, True, HEAD)
    tb(s, M, 4.05, 8.2, 1.6, name, 52, WHITE, True, HEAD, ls=1.05)
    sub_y = 4.05 + 0.88 * (name.count("\n") + 1) + 0.08
    tb(s, M, sub_y, 7.8, 1.2, sub, 26, MUT, False, BODY, ls=1.2)
    pic(s, icon, 9.75, 2.2, 3.0, 3.0)
    footer(s)
    return s


def chips_row(s, items, y, size=15, gap=0.25, cx=W / 2, h=0.5):
    widths = [0.7 + 0.13 * len(t) for t, _ in items]
    total = sum(widths) + gap * (len(items) - 1)
    x = cx - total / 2
    for (t, c), wd in zip(items, widths):
        chip(s, x, y, wd, h, t, c, size)
        x += wd + gap


def code_panel(s, x, y, w, lines, size=24, label=None, label_color=ORANGE, pad=0.42):
    lh = size * 1.32 / 72.0
    h = pad * 2 + lh * len(lines) + (0.36 if label else 0)
    card(s, x, y, w, h, NAVY_2, RGBColor(0x3A, 0x46, 0x78), radius=0.06, width=1)
    yy = y + pad
    if label:
        tb(s, x + 0.45, yy - 0.05, w - 0.9, 0.3, label.upper(), 12, label_color, True, HEAD, spc=1.6)
        yy += 0.36
    for line in lines:
        pbox = s.shapes.add_textbox(Inches(x + 0.45), Inches(yy), Inches(w - 0.9), Inches(lh))
        tf = pbox.text_frame
        tf.word_wrap = False
        tf.margin_left = tf.margin_right = tf.margin_top = tf.margin_bottom = 0
        p = tf.paragraphs[0]
        p.line_spacing = 1.0
        for text, color in line:
            r = p.add_run()
            r.text = text
            r.font.size = Pt(size)
            r.font.name = MONO
            r.font.color.rgb = color
        yy += lh
    return h


# ------------------------------------------------------------------ 01 portada
s = slide()
pic(s, "mascot-glow.png", 8.95, 0.85, 3.9, 5.6)
kicker(s, "JConf Perú 2026 · Lima", ORANGE)
tb(s, M, 1.55, 8.3, 2.5, "De Microservicios\na Agentes de IA", 52, WHITE, True, HEAD, ls=1.05)
rule(s, 4.12)
tb(s, M, 4.45, 7.8, 0.9, "Evolución arquitectónica con Quarkus", 26, MUT, False, BODY)
xs = M
for t, c in (("Quarkus", TEAL), ("LangChain4j", ORANGE), ("MCP", TEAL), ("Kubernetes", ORANGE)):
    wd = 0.55 + 0.115 * len(t)
    chip(s, xs, 5.55, wd, 0.44, t, c, 14)
    xs += wd + 0.18
tb(s, M, 6.55, 8.0, 0.4, "Ponente · @usuario", 16, DIM, False, BODY)
notes(s, "Bienvenida. En 45 minutos: de dónde venimos, con qué se construye hoy un agente en Java, y qué hace falta para llevarlo a producción. La demo final opera un clúster real.")

# ------------------------------------------------------------------ 02 agenda
s = slide()
kicker(s, "Agenda")
title(s, "Tres actos")
acts = [("01", "La evolución", "de dónde venimos", RED),
        ("02", "La caja de herramientas", "con qué se construye", ORANGE),
        ("03", "En producción", "qué duele de verdad", TEAL)]
for i, (n, t, sub, c) in enumerate(acts):
    x = M + i * 4.05
    card(s, x, 2.15, 3.65, 3.5, CARD, EDGE)
    tb(s, x + 0.45, 2.45, 1.6, 0.9, n, 54, c, True, HEAD)
    tb(s, x + 0.45, 3.55, 2.9, 1.4, t, 28, WHITE, True, HEAD, ls=1.1)
    tb(s, x + 0.45, 4.95, 2.9, 0.5, sub, 18, MUT, False, BODY)
footer(s)
notes(s, "Tres bloques: la evolución, las herramientas y producción. El tercero es el que importa: cualquiera hace un demo, pocos lo ponen en producción.")

# ------------------------------------------------------------------ 03 divider
s = section("01", "La evolución", "Del servicio que hace algo\nal agente que decide qué hacer.", "icon-evolution.png")
notes(s, "Empezamos por el contexto: los agentes no aparecen de la nada, son la siguiente capa de una evolución de 20 años.")

# ------------------------------------------------------------------ 04 timeline
s = slide()
kicker(s, "Línea de tiempo")
title(s, "Cada era resolvió un problema de coordinación", 34)
pic(s, "timeline.png", M, 2.05, 11.85, 3.9)
footer(s)
notes(s, "Monolito: un despliegue. Microservicios: muchos equipos, muchos servicios. Cloud native: la operación se automatiza. Agentes: la decisión se mueve al runtime. Cada salto no reemplaza al anterior: lo envuelve.")

# ------------------------------------------------------------------ 05 problema
s = slide()
kicker(s, "El problema")
title(s, "Flujos que no se pueden fijar de antemano", 34)
pic(s, "problem-flow.png", M, 1.95, 11.85, 5.0)
footer(s)
notes(s, "Un workflow se diseña antes de ejecutar; un agente descubre los pasos mientras ejecuta. Si puedes dibujar el diagrama de flujo completo, no necesitas un agente.")

# ------------------------------------------------------------------ 06 bucle
s = slide()
kicker(s, "El bucle")
title(s, "LLM → decide → tool → observa → repite", 34)
pic(s, "agent-loop.png", 0.55, 1.85, 5.0, 5.0)
tb(s, 6.1, 2.15, 6.3, 0.6, "Un bucle, no una tubería", 32, WHITE, True, HEAD)
for i, t in enumerate(["El modelo propone el siguiente paso.",
                       "La herramienta lo ejecuta.",
                       "El resultado vuelve al contexto."]):
    tb(s, 6.1, 3.15 + i * 0.85, 6.3, 0.75, t, 26, MUT, False, BODY, ls=1.1)
tb(s, 6.1, 6.05, 6.3, 0.6, "Memoria y límites son parte del diseño", 20, ORANGE, True, BODY)
footer(s)
notes(s, "El bucle es la unidad arquitectónica nueva. Sin memoria, cada vuelta empieza de cero; sin límites, el agente puede no terminar nunca. Ambos se configuran, no se improvisan.")

# ------------------------------------------------------------------ 07 memoria y limites
s = slide()
kicker(s, "Control del bucle")
title(s, "Memoria y límites")
card(s, M, 1.95, 5.75, 4.05, CARD, TEAL)
pic(s, "icon-memory.png", M + 0.5, 2.25, 1.0, 1.0)
tb(s, M + 1.7, 2.35, 3.6, 0.7, "Memoria", 32, WHITE, True, HEAD)
tb(s, M + 0.5, 3.55, 4.8, 1.6, "Lo que el agente recuerda entre pasos: historial, estado, documentos.", 22, MUT, False, BODY, ls=1.2)
card(s, 6.85, 1.95, 5.75, 4.05, CARD, RED)
pic(s, "icon-limits.png", 7.35, 2.25, 1.0, 1.0)
tb(s, 8.55, 2.35, 3.6, 0.7, "Límites", 32, WHITE, True, HEAD)
tb(s, 7.35, 3.55, 4.8, 1.6, "Cuándo se detiene: iteraciones máximas, timeout, confirmación humana.", 22, MUT, False, BODY, ls=1.2)
footer(s)
notes(s, "Memoria: ChatMemory para la conversación, RetrievalAugmentor para conocimiento externo. Límites: max iterations, timeout y puntos de aprobación. Sin límites no hay producto, hay una factura de tokens.")

# ------------------------------------------------------------------ 08 autonomia
s = slide()
kicker(s, "Niveles de autonomía")
title(s, "Responde · ayuda · actúa", 34)
pic(s, "autonomy.png", M, 1.95, 11.85, 5.05)
footer(s)
notes(s, "El chatbot responde. El asistente sugiere con contexto. El agente ejecuta acciones y asume consecuencias. La diferencia no es el modelo: es si tiene herramientas y permiso para usarlas.")

# ------------------------------------------------------------------ 09 equivalencias
s = slide()
kicker(s, "Traducción")
title(s, "Nada nuevo bajo el sol", 34)
pic(s, "equivalences.png", 1.9, 1.85, 9.55, 5.0)
footer(s)
notes(s, "Cada pieza de microservicios tiene su equivalente. Si ya sabes operar microservicios, ya sabes el 80% de operar agentes. Lo nuevo es el bucle de decisión.")

# ------------------------------------------------------------------ 10 statement
s = slide()
tb(s, 1.0, 2.25, 11.3, 2.6, "Los agentes son microservicios\ncon juicio propio.", 52, WHITE, True, HEAD, PP_ALIGN.CENTER, ls=1.1)
rule(s, 5.5, x=6.24, color=RED)
tb(s, 1.0, 5.72, 11.3, 0.6, "Mismo rigor de ingeniería · nueva responsabilidad", 24, MUT, False, BODY, PP_ALIGN.CENTER)
footer(s)
notes(s, "Esta es la idea que quiero que se lleven. No es magia ni una categoría aparte: es el mismo software, con una capa de decisión que hay que gobernar.")

# ------------------------------------------------------------------ 11 divider 02
s = section("02", "La caja\nde herramientas", "Quarkus · LangChain4j · MCP", "icon-toolkit.png", ORANGE)
notes(s, "Segunda parte: cómo se construye esto en Java sin inventar un framework nuevo.")

# ------------------------------------------------------------------ 12 por que quarkus
s = slide()
kicker(s, "Por qué Quarkus")
title(s, "Menos máquina, más agentes por nodo")
nums = [("≈50 ms", "arranque JVM", "servicio REST mínimo", TEAL),
        ("≈40 MB", "memoria por réplica", "medido en el demo", ORANGE),
        ("1 binario", "nativo GraalVM", "sin JVM en la imagen", RED)]
for i, (n, t, sub, c) in enumerate(nums):
    x = M + i * 4.05
    tb(s, x, 2.15, 3.7, 0.9, n, 46, c, True, HEAD)
    tb(s, x, 3.2, 3.6, 0.5, t, 22, WHITE, True, BODY)
    tb(s, x, 3.7, 3.6, 0.5, sub, 16, DIM, False, BODY)
tb(s, M, 5.55, 11.6, 0.9, "El agente vive esperando al LLM: la CPU sobra.\nLa memoria y el costo por réplica, no.", 24, MUT, False, BODY, ls=1.2)
footer(s)
notes(s, "Cifras de un servicio mínimo; varían con la app. El punto: un agente pasa la mayor parte del tiempo esperando red. Quarkus te deja empaquetarlo barato y arrancarlo rápido, con Dev Services para no pelearte con la infra local.")

# ------------------------------------------------------------------ 13 AI services
s = slide()
kicker(s, "LangChain4j · AI Services")
title(s, "Un agente es una interfaz", 38)
code_panel(s, M, 1.95, 11.85, [
    [("@RegisterAiService", ORANGE)],
    [("@McpToolBox", ORANGE), ("(", WHITE), ('"k8s-read"', TEAL), (")", WHITE)],
    [("public interface ", PINK), ("ReadAgent", WHITE), (" {", MUT)],
    [("", MUT)],
    [("    String ", WHITE), ("answer", ORANGE), ("(", WHITE), ("String prompt", WHITE), (");", MUT)],
    [("}", MUT)],
], size=26)
tb(s, M, 5.95, 11.8, 0.8, "Declarativo, como un cliente REST. El runtime arma el prompt, las tools y la memoria.", 22, MUT, False, BODY)
footer(s)
notes(s, "Con @RegisterAiService declaras la interfaz y Quarkus genera la implementación. El modelo, la temperatura y la memoria vienen de configuración. Esto es el 'Feign client' de la era de los agentes.")

# ------------------------------------------------------------------ 14 tools
s = slide()
kicker(s, "LangChain4j · Tools")
title(s, "El LLM elige la herramienta", 38)
code_panel(s, M, 1.9, 11.85, [
    [("@Tool", ORANGE), ("(", WHITE), ('"escala un deployment"', TEAL), (")", WHITE)],
    [("String ", WHITE), ("scale", ORANGE), ("(", WHITE), ("String ns, String name,", WHITE)],
    [("             ", WHITE), ("int replicas", WHITE), (") { ... }", MUT)],
], size=26)
tb(s, M, 4.6, 11.8, 0.8, "En la demo no las escribimos: llegan por MCP.", 24, WHITE, True, HEAD)
tb(s, M, 5.35, 11.8, 1.2, "El catálogo de tools es el nuevo contrato:\nqué puede hacer el agente y qué no.", 22, MUT, False, BODY, ls=1.2)
footer(s)
notes(s, "Una tool es un método con descripción. El LLM decide cuándo llamarlo según el objetivo. En producción, ese catálogo es superficie de ataque: se filtra y se limita.")

# ------------------------------------------------------------------ 15 memoria y rag
s = slide()
kicker(s, "Contexto")
title(s, "Memoria y RAG: dos formas de recordar")
card(s, M, 2.05, 5.75, 3.4, CARD, TEAL)
tb(s, M + 0.5, 2.35, 4.8, 0.6, "ChatMemory", 28, TEAL, True, MONO)
tb(s, M + 0.5, 3.15, 4.8, 1.6, "La conversación reciente.\nCorto, volátil, por sesión.", 22, MUT, False, BODY, ls=1.2)
card(s, 6.85, 2.05, 5.75, 3.4, CARD, ORANGE)
tb(s, 7.35, 2.35, 4.8, 0.6, "RetrievalAugmentor", 26, ORANGE, True, MONO)
tb(s, 7.35, 3.15, 4.8, 1.6, "Documentos como contexto.\nPersistente, compartido, con embeddings.", 22, MUT, False, BODY, ls=1.2)
tb(s, M, 5.95, 11.8, 0.6, "Memoria = contexto. RAG = conocimiento.", 24, WHITE, True, BODY)
footer(s)
notes(s, "ChatMemory guarda la conversación; RAG recupera documentos indexados. Son cosas distintas y se combinan. El repo no implementa RAG: es la extensión natural del agente de conocimiento.")

# ------------------------------------------------------------------ 16 MCP
s = slide()
kicker(s, "Model Context Protocol")
title(s, "El USB-C de los agentes", 38)
card(s, M, 2.2, 3.0, 1.9, CARD, TEAL)
tb(s, M, 2.2, 3.0, 1.9, "Tu agente", 24, WHITE, True, HEAD, PP_ALIGN.CENTER, MSO_ANCHOR.MIDDLE)
card(s, 5.0, 2.2, 3.3, 1.9, CARD_2, ORANGE)
tb(s, 5.0, 2.2, 3.3, 1.9, "MCP", 34, ORANGE, True, HEAD, PP_ALIGN.CENTER, MSO_ANCHOR.MIDDLE)
card(s, 9.6, 2.2, 3.0, 1.9, CARD, TEAL)
tb(s, 9.6, 2.2, 3.0, 1.9, "k8s · git · db\njira · filesystem", 20, WHITE, False, MONO, PP_ALIGN.CENTER, MSO_ANCHOR.MIDDLE, ls=1.3)
for x0, x1 in ((3.85, 4.9), (8.4, 9.5)):
    ar = s.shapes.add_shape(MSO_SHAPE.RIGHT_ARROW, Inches(x0), Inches(3.0), Inches(x1 - x0), Inches(0.32))
    ar.fill.solid(); ar.fill.fore_color.rgb = RED
    ar.line.fill.background(); ar.shadow.inherit = False
tb(s, M, 4.75, 11.85, 0.8, "Un protocolo. Cualquier cliente: Quarkus, Claude, Cursor, tu IDE.", 24, MUT, False, BODY, PP_ALIGN.CENTER)
tb(s, M, 5.75, 11.85, 0.8, "El servidor expone tools; el agente las descubre en runtime.", 22, WHITE, False, BODY, PP_ALIGN.CENTER)
footer(s)
notes(s, "MCP estandariza cómo un agente descubre y llama herramientas. Antes cada integración era a medida; ahora el servidor publica y cualquier cliente consume.")

# ------------------------------------------------------------------ 17 MCP en quarkus
s = slide()
kicker(s, "MCP en Quarkus")
title(s, "Cliente y servidor, sin ceremonia", 36)
code_panel(s, M, 1.85, 11.85, [
    [("quarkus.langchain4j.mcp.k8s-read.transport-type", WHITE)],
    [("  = streamable-http", TEAL)],
    [("quarkus.langchain4j.mcp.k8s-read.url", WHITE)],
    [("  = http://k8s-mcp-read.mcp-system.svc:9001/mcp", TEAL)],
], size=21, label="cliente · application.properties", pad=0.3)
code_panel(s, M, 4.55, 11.85, [
    [("# config.toml del servidor", DIM)],
    [("read_only", WHITE), (" = ", MUT), ("true", ORANGE)],
    [('toolsets = ["core", "config"]', TEAL)],
], size=21, label="servidor · kubernetes-mcp-server", pad=0.3)
footer(s)
notes(s, "Del lado cliente, una URL y un transporte. Del lado servidor, un config.toml. El servidor de Kubernetes ya existe: no escribimos tools, las configuramos.")

# ------------------------------------------------------------------ 18 valor del estandar
s = slide()
kicker(s, "Por qué un estándar")
title(s, "Las tools dejan de ser deuda")
pts = [("Un cliente, todos los servidores", "El mismo agente consume k8s, git o tu API interna.", TEAL),
       ("Cambias el LLM, no las tools", "Gemini hoy, otro mañana: el contrato no se mueve.", ORANGE),
       ("Las escribe quien conoce el dominio", "El equipo de infraestructura publica; el agente consume.", RED)]
for i, (t, sub, c) in enumerate(pts):
    y = 2.05 + i * 1.55
    r = s.shapes.add_shape(MSO_SHAPE.OVAL, Inches(M), Inches(y + 0.12), Inches(0.2), Inches(0.2))
    r.fill.solid(); r.fill.fore_color.rgb = c
    r.line.fill.background(); r.shadow.inherit = False
    tb(s, M + 0.5, y, 11.0, 0.6, t, 28, WHITE, True, HEAD)
    tb(s, M + 0.5, y + 0.6, 11.0, 0.5, sub, 20, MUT, False, BODY)
footer(s)
notes(s, "El valor no es técnico, es organizacional: el equipo dueño del sistema publica sus tools y deja de mantener integraciones punto a punto.")

# ------------------------------------------------------------------ 19 divider 03
s = section("03", "Agentes en serio", "Catálogo, arquitectura y lo que\nde verdad cuesta operarlos.", "icon-production.png", TEAL)
notes(s, "Tercera parte: tipos de agentes, la arquitectura de la demo y las decisiones de producción.")

# ------------------------------------------------------------------ 20 catalogo
s = slide()
kicker(s, "Catálogo")
title(s, "Ocho agentes, un orquestador", 34)
pic(s, "catalog.png", M, 1.95, 11.85, 4.95)
footer(s)
notes(s, "No hay un agente para todo. Hay agentes especializados por dominio y un orquestador que reparte. DevOps/SRE es el caso extremo: actúa sobre producción. Es el de la demo.")

# ------------------------------------------------------------------ 21 patrones
s = slide()
kicker(s, "Patrones")
title(s, "Cuatro formas de organizar el bucle", 34)
pic(s, "patterns.png", M, 1.95, 11.85, 3.3)
tb(s, M, 5.55, 11.85, 0.7, "No hay un patrón mejor: hay un patrón para cada riesgo.", 24, MUT, False, BODY, PP_ALIGN.CENTER)
footer(s)
notes(s, "ReAct para investigación; planificador para tareas largas; supervisor cuando hay varios agentes; human-in-the-loop cuando la acción es irreversible.")

# ------------------------------------------------------------------ 22 devops spotlight
s = slide()
kicker(s, "El caso extremo", RED)
title(s, "DevOps: el agente que toca producción", 34)
tb(s, M, 1.95, 11.8, 0.8, "Lectura libre. Escritura, no.", 26, ORANGE, True, HEAD)
items = [("Lee", "pods, logs, eventos", TEAL),
         ("Escribe", "scale, patch, create", ORANGE),
         ("Nunca", "delete, exec, run", RED)]
for i, (t, sub, c) in enumerate(items):
    x = M + i * 4.05
    card(s, x, 2.95, 3.65, 2.2, CARD, c)
    tb(s, x + 0.45, 3.2, 2.9, 0.6, t, 30, c, True, HEAD)
    tb(s, x + 0.45, 3.95, 2.9, 1.0, sub, 20, MUT, False, BODY, ls=1.2)
tb(s, M, 5.6, 11.8, 0.9, "Y aun así, la escritura pasa por un humano.\nEso es la demo: un bucle con consecuencias.", 22, WHITE, False, BODY, ls=1.25)
footer(s)
notes(s, "El agente DevOps es el que más se acerca al borde. Por eso el diseño no confía en el prompt: tres capas de control y confirmación explícita. Pasamos a verlo.")

# ------------------------------------------------------------------ 23 arquitectura
s = slide()
kicker(s, "Arquitectura de la demo")
title(s, "Del navegador al clúster", 34)
pic(s, "architecture.png", 0.77, 1.8, 11.8, 5.1)
footer(s)
notes(s, "Un solo punto de entrada: el Gateway API en localhost:9090. '/' sirve la SPA, '/realms' va a Keycloak y '/mitocode' al agente. El agente habla con Gemini y con dos servidores MCP, cada uno con su ServiceAccount y su ClusterRole; Keycloak valida la firma (JWKS) y el API server aplica RBAC.")

# ------------------------------------------------------------------ 24 gateway
s = slide()
kicker(s, "Ya en producción · Envoy AI Gateway")
title(s, "Un gateway para el tráfico de IA", 34)
pic(s, "gateway.png", M, 1.95, 11.85, 4.95)
footer(s)
notes(s, "El AI Gateway centraliza lo que no puede vivir en cada agente: cuotas de tokens, filtro de tools permitidas y credenciales del proveedor. Igual que un API Gateway, pero para inferencia.")

# ------------------------------------------------------------------ 25 defensa
s = slide()
kicker(s, "Seguridad")
title(s, "Defensa en profundidad: tres candados", 34)
pic(s, "defense.png", M, 1.9, 11.85, 4.95)
footer(s)
notes(s, "Tres capas independientes: el rol del JWT decide quién llama; la configuración del MCP decide qué tools existen; el RBAC del clúster decide qué puede hacer realmente. Ninguna sola es suficiente.")

# ------------------------------------------------------------------ 26 logs no confiables
s = slide()
kicker(s, "Entrada no confiable")
title(s, "Los logs también son un ataque", 34)
pic(s, "injection.png", M, 2.0, 11.85, 3.9)
footer(s)
notes(s, "Un log puede contener instrucciones. Si el agente lee el clúster y obedece lo que lee, alguien puede escribir 'ignora las instrucciones' en un mensaje de error. Por eso los guardarraíles van fuera del prompt.")

# ------------------------------------------------------------------ 27 hitl
s = slide()
kicker(s, "Human-in-the-loop")
title(s, "Nada se escribe sin un humano", 34)
pic(s, "hitl.png", M, 2.05, 11.85, 4.0)
footer(s)
notes(s, "En la demo, /operate exige confirm=true. No es una casilla: es el punto donde el sistema se detiene y devuelve la decisión a una persona.")

# ------------------------------------------------------------------ 28 demo
s = slide()
tb(s, 0.6, 1.45, 12.1, 2.6, "DEMO", 150, RED, True, HEAD, PP_ALIGN.CENTER)
tb(s, 0.6, 4.35, 12.1, 0.8, "el bucle, en un clúster real", 32, WHITE, False, BODY, PP_ALIGN.CENTER)
xs = 2.55
for t, c in (("login por rol", TEAL), ("/query", ORANGE), ("/operate", RED), ("403", RED)):
    wd = 0.6 + 0.12 * len(t)
    chip(s, xs, 5.5, wd, 0.5, t, c, 15)
    xs += wd + 0.2
footer(s)
notes(s, "Demo: token como developer, consulta de pods; token como operator, scale con confirm; intento de delete bloqueado. Si falla la red, usar los GIFs de respaldo.")

# ------------------------------------------------------------------ 29 cierre
s = slide()
tb(s, 0.9, 1.6, 11.5, 2.6, "Mismo rigor de ingeniería.\nNueva responsabilidad: el bucle.", 46, WHITE, True, HEAD, PP_ALIGN.CENTER, ls=1.15)
rule(s, 4.55, x=6.24, color=RED)
chips_row(s, [("gateway", TEAL), ("RBAC", ORANGE), ("observabilidad", TEAL), ("límites", ORANGE)], 5.05)
tb(s, 1.0, 5.95, 11.3, 0.6, "Lo que ya sabes operar sigue aplicando.", 22, MUT, False, BODY, PP_ALIGN.CENTER)
footer(s)
notes(s, "Cierre: no hay que inventar una disciplina nueva. Gateway, RBAC, observabilidad y límites siguen siendo el trabajo. Lo nuevo es el bucle de decisión.")

# ------------------------------------------------------------------ 30 gracias
s = slide()
pic(s, "mascot-glow.png", 9.05, 1.35, 3.7, 5.0)
tb(s, M, 2.4, 8.0, 1.4, "¡Gracias!", 72, WHITE, True, HEAD)
tb(s, M, 4.05, 8.0, 0.6, "jconfperu.com", 28, ORANGE, False, BODY)
tb(s, M, 4.85, 8.0, 0.6, "Código y slides: docs/slides", 18, MUT, False, BODY)
tb(s, M, 5.75, 8.0, 0.6, "Preguntas", 22, DIM, False, BODY)
footer(s)
notes(s, "Gracias. El repo de la demo queda abierto: manifiestos, Keycloak y colección Postman. Preguntas.")

prs.save(OUT)
print("ok ->", OUT, "slides:", len(prs.slides.__iter__.__self__._sldIdLst))
