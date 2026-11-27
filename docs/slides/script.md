# Guion de la charla — De Microservicios a Agentes de IA

**Duración objetivo:** 45 min de charla + 8–10 min de demo + preguntas.
**Regla:** la slide dice poco; el guion dice lo que falta. No leer las slides.

| Bloque | Slides | Tiempo |
|---|---|---|
| Acto 1 · La evolución | 01–10 | 13 min |
| Acto 2 · La caja de herramientas | 11–18 | 13 min |
| Acto 3 · En serio + demo | 19–30 | 19 min |

---

## Acto 1 — La evolución

### 01 · Portada
Buenas. Soy `<nombre>`, trabajo en `<empresa>`. En los últimos años construimos microservicios; ahora nos piden "agentes". Hoy quiero mostrar que no son dos mundos: es la misma ingeniería con una capa nueva de decisión. Todo lo que van a ver corre en un clúster kind, con Quarkus, Keycloak y Gemini.

### 02 · Tres actos
Tres bloques: de dónde venimos, con qué se construye hoy en Java, y qué hace falta para llevarlo a producción. El tercero es el que importa.

### 03 · División 01
Empecemos por el contexto. Los agentes no aparecen de la nada: son la siguiente capa de una evolución de veinte años.

### 04 · Línea de tiempo
- **Monolito (2005):** un despliegue, un equipo. El problema era escalar.
- **Microservicios (2015):** muchos servicios, muchos equipos. El problema pasó a ser coordinar.
- **Cloud native (2020):** contenedores y Kubernetes automatizan la operación.
- **Agentes (2026):** lo que se mueve al runtime es la decisión.

Frase: *cada era no reemplaza a la anterior, la envuelve*. Los agentes corren sobre microservicios y Kubernetes.

### 05 · El problema
Un workflow se diseña antes de ejecutarse: todos los pasos están previstos. Un agente descubre los pasos mientras ejecuta, con lo que observa.
Señalar: a la izquierda se recompila; a la derecha se decide.
*Si puedes dibujar el diagrama de flujo completo, no necesitas un agente.*

### 06 · El bucle
El bucle es la nueva unidad arquitectónica: el modelo propone, la tool ejecuta, el resultado vuelve al contexto, y se repite.
Señalar memoria (arriba) y límites (abajo): sin memoria cada vuelta empieza de cero; sin límites el bucle no termina. Las dos cosas se configuran.

### 07 · Memoria y límites
- Memoria: historial de la conversación, estado, documentos recuperados.
- Límites: máximo de iteraciones, timeout, confirmación humana.
Sin límites no hay producto: hay una factura de tokens.

### 08 · Chatbot · Asistente · Agente
El chatbot responde. El asistente ayuda con contexto. El agente actúa y asume consecuencias.
*La diferencia no es el modelo: es si tiene herramientas y permiso para usarlas.*

### 09 · Equivalencias
Recorrer rápido, sin leer todo: service discovery → catálogo de tools/MCP; API Gateway → AI Gateway; circuit breaker → guardarraíles; observabilidad → traza del bucle; RBAC → roles + RBAC.
*Si ya operas microservicios, ya sabes el 80%.*

### 10 · Idea ancla
"Los agentes son microservicios con juicio propio." Mismo rigor de ingeniería, nueva responsabilidad.

---

## Acto 2 — La caja de herramientas

### 11 · División 02
¿Cómo se construye esto en Java sin inventar un framework nuevo?

### 12 · Por qué Quarkus
Tres números: arranque en decenas de milisegundos, poca memoria por réplica, un binario nativo.
Aclarar: son cifras de un servicio mínimo, varían con la app. El punto es que un agente pasa el tiempo esperando al LLM; la CPU sobra, la memoria y el costo por réplica no. Y Dev Services te evita pelear con la infra local.

### 13 · AI Services
Con `@RegisterAiService` declaras la interfaz; Quarkus genera la implementación. Es el "Feign client" de la era de los agentes: el runtime arma prompt, tools y memoria.
Mostrar el código de `ReadAgent` del repo.

### 14 · Tools
Un método con descripción es una tool. El LLM decide cuándo llamarla.
En la demo no las escribimos: el servidor MCP de Kubernetes ya las publica. *El catálogo de tools es el nuevo contrato.*

### 15 · Memoria y RAG
`ChatMemory` guarda la conversación; `RetrievalAugmentor` recupera documentos indexados. Son cosas distintas y se combinan.
Aclarar: el repo no implementa RAG; es la extensión natural del agente de conocimiento.

### 16 · MCP
MCP es el USB-C de los agentes: un protocolo, cualquier cliente (Quarkus, Claude, Cursor, tu IDE). El servidor expone tools; el agente las descubre en runtime.

### 17 · MCP en Quarkus
Cliente: una URL y un transporte en `application.properties`. Servidor: un `config.toml`.
Mostrar que el servidor de Kubernetes ya existe: no escribimos tools, las configuramos.

### 18 · Por qué un estándar
El valor no es técnico, es organizacional: un cliente para todos los servidores; cambias el LLM sin tocar las tools; las escribe el equipo dueño del sistema. Se acaban las integraciones punto a punto.

---

## Acto 3 — Agentes en serio

### 19 · División 03
Tipos de agentes, la arquitectura de la demo y las decisiones de producción.

### 20 · Catálogo
No hay un agente para todo. Ocho especialidades y un orquestador que reparte.
Señalar DevOps/SRE en rojo: es el caso extremo, actúa sobre producción, y es el de la demo.

### 21 · Patrones
ReAct para investigar; planificador para tareas largas; supervisor cuando hay varios agentes; human-in-the-loop cuando la acción es irreversible.
*No hay un patrón mejor: hay un patrón para cada riesgo.*

### 22 · DevOps / SRE
Lectura libre; escritura no destructiva; nunca delete/exec. Y aun así la escritura pasa por un humano.
Transición: *"eso es la demo: un bucle con consecuencias".*

### 23 · Arquitectura
Recorrer el diagrama de arriba abajo y de centro a lados: navegador → **Gateway API** (una sola entrada, `localhost:9090`) → `agent-ui` en `/`, Keycloak en `/realms` y el agente en `/mitocode`. El agente habla con Gemini y con dos servidores MCP; los dos convergen en el API server, y RBAC decide qué puede hacer cada ServiceAccount.
Destacar la simetría lectura/escritura (dos servidores, dos ServiceAccounts) y que Keycloak aparece dos veces en el flujo: sirve el login por `/realms` y valida la firma del JWT por JWKS.

### 24 · AI Gateway
En producción, el tráfico de IA se centraliza: cuotas de tokens por equipo, filtro de tools permitidas y credenciales del proveedor en un solo lugar. Igual que un API Gateway, pero para inferencia.

### 25 · Defensa en profundidad
Tres capas independientes: el rol del JWT decide quién llama; la configuración del MCP decide qué tools existen; el RBAC decide qué puede hacer realmente.
Ninguna sola es suficiente: si confías solo en el prompt, no tienes seguridad.

### 26 · Logs no confiables
Un log puede contener instrucciones. Si el agente lee el clúster y obedece lo que lee, alguien escribe "ignora las instrucciones" en un mensaje de error.
Por eso los guardarraíles van fuera del prompt.

### 27 · Human-in-the-loop
En la demo, `/operate` exige `confirm: true`. No es una casilla: es el punto donde el sistema se detiene y devuelve la decisión a una persona.

### 28 · DEMO
Guion abajo.

### 29 · Cierre
No hay que inventar una disciplina nueva: gateway, RBAC, observabilidad y límites siguen siendo el trabajo. Lo nuevo es el bucle de decisión.

### 30 · Gracias
Repo abierto con manifiestos, Keycloak y colección Postman. Preguntas.

---

## Guion de demo (8–10 min)

**Preparación (antes de entrar):**
```bash
kind get clusters                     # k8s-demos-cluster
kubectl config use-context kind-k8s-demos-cluster
kubectl -n mcp-system get pods        # agente + mcp-read + mcp-write
kubectl -n front-apps get pods        # agent-ui + gateway (Istio)
bash k8s/scripts/port-forward-all.sh  # gateway 9090, agente 8080, Keycloak 8090
```
Abrir `http://localhost:9090/` (la SPA `agent-ui`) y tener Postman con el entorno
`agent-ai-quarkus-mitocode-env` como plan B. Respaldo final: GIF/capturas de los
tres pasos por si falla la red o el LLM.

**1. Login por rol (1 min)**
```bash
curl -s -X POST http://localhost:9090/realms/jconf/protocol/openid-connect/token \
  -d grant_type=password -d client_id=agent-ai-client \
  -d username=developer -d password=jconf2026 | jq -r .access_token
```
Comentar: un solo punto de entrada (`:9090`); el Gateway enruta `/realms` a
Keycloak. Tres usuarios, tres roles: `developer`, `operator`, `sre`.

**2. Consulta como `developer` (3 min)**
Desde la UI o con curl contra el Gateway:
```bash
curl -s -X POST http://localhost:9090/mitocode/api/v1/agent-ai-quarkus/query \
  -H "Authorization: Bearer $DEV" -H "Content-Type: application/json" \
  -H "traceparent: 00-<32hex>-<16hex>-01" \
  -d '{"message":"¿qué pods están fallando en el namespace mcp-system?"}'
```
Señalar mientras corre:
- que todo entró por `:9090` y el Gateway enrutó `/mitocode`;
- el `traceparent` en la request y el `trace_id` en los logs (`[START]` / `[END]`);
- que el agente eligió tools de `k8s-mcp-read` (read-only);
- la respuesta en `GenericResponseDto.data.agent`.

**3. Escritura como `operator` (3 min)**
```bash
curl -s -X POST http://localhost:9090/mitocode/api/v1/agent-ai-quarkus/operate \
  -H "Authorization: Bearer $OP" -H "Content-Type: application/json" \
  -H "traceparent: 00-<32hex>-<16hex>-01" \
  -d '{"message":"escala el deployment k8s-mcp-read a 2 réplicas","confirm":true}'
```
Mostrar el scale en el clúster con `kubectl -n mcp-system get deploy`.

**4. Los candados (2 min)**
- Mismo `/operate` con el token de `developer` → **403**.
- Pedir "elimina los pods" como `operator` → la tool no existe en `k8s-mcp-write` (`disabled_tools`), y el RBAC tampoco permite `delete`.
- Cerrar: *tres capas, tres oportunidades de decir que no*.

**5. Vuelta a la slide 29.**

---

## Preguntas frecuentes (para Q&A)

- **¿Costo?** El agente espera red; el costo está en tokens y en la memoria del pod, no en CPU. De ahí el gateway con cuotas.
- **¿Alucinaciones?** Se acotan con tools acotadas, temperature 0, RBAC y confirmación; no con "mejores prompts".
- **¿Por qué no un workflow?** Si el camino es conocido, un workflow es más barato, testeable y determinista. El agente es para lo que no se puede fijar.
- **¿MCP reemplaza a las APIs?** No: las envuelve. El MCP server es un adaptador con contrato de tools.
- **¿Quarkus vs Spring AI?** Mismo concepto; Quarkus pesa menos por réplica y arranca más rápido, lo que importa cuando tienes decenas de agentes.
