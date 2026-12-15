# Postman — pruebas del agente

| Archivo | Para qué |
|---|---|
| `agent-direct.postman_collection.json` + `agent-direct.postman_environment.json` | **Nivel 1**: el agente desplegado, directo por `:8080`. No usa la UI ni el gateway de la UI. |
| `agent-ai-quarkus.postman_collection.json` + `agent-ai-quarkus-jconfperu-env.postman_environment.json` | Colección completa de la demo (diagnóstico, caché, guardrails, RAG…). |

## Nivel 1 — agente directo (`agent-direct`)

Prueba el contrato del agente sin UI. El agente sí habla con el `mcp-gateway`
internamente, así que un `/query` correcto demuestra de paso el camino
agente → `mcp-gateway` → `k8s-mcp-read`.

- **Root path:** `/jconfperu/api/v1/agent-ai-quarkus`
- **Entrada:** `:9090` (infra-gateway), **no** `:8080`
- **Variables:** `baseUrl = http://localhost:9090/jconfperu/api/v1/agent-ai-quarkus`

### Requisitos

```bash
# borde del demo (único camino al agente cuando la malla está activa)
kubectl --context kind-k8s-demos-cluster -n istio-ingress-infra port-forward svc/infra-gateway-istio 9090:80

# Keycloak para los tokens (obligatorio)
kubectl --context kind-k8s-demos-cluster -n keycloak port-forward svc/keycloak 8090:8080
```

> **Por qué no `:8080`**: con la PoC de authN en la malla, el agent-ai-quarkus valida
> el JWT en su sidecar. `kubectl port-forward` conecta por **loopback dentro del
> pod**, y el sidecar no intercepta loopback → la petición llega sin
> `x-jwt-payload` y la app responde `401`. El port-forward directo al agente queda
> reservado para depurar sin malla.

### Cómo ejecutarla

1. Importa la colección y el entorno `agent-direct-env`; selecciona el entorno.
2. Ejecuta la carpeta `1. Auth (Keycloak)` (rellena `developerToken`,
   `operatorToken` y `sreToken`).
3. Lanza el resto con **Collection Runner**, en orden. El orden importa:
   - el `HIT` de caché necesita ejecutarse dentro de los **60 s** del `MISS`
     (misma pregunta + mismo `conversationId`);
   - la memoria del turno 2 depende del turno 1 en el mismo `conversationId`.

Cada request lleva un `traceparent` nuevo generado en el *pre-request* de la
colección; las pruebas de error lo omiten a propósito.

### Qué cubre y qué debe dar

| Carpeta | Casos | Esperado |
|---|---|---|
| 1. Auth | login developer/operator/sre | `200` + token y rol en `realm_access.roles` |
| 2. Contrato y seguridad | sin `traceparent`, `traceparent` inválido, sin JWT, `developer` en `/operate`, `/operate` sin `confirm` | `400`, `400`, `403` (malla), `403` (malla), `400` |
| 3. Read | `/query` (MISS), misma pregunta (HIT), memoria turno 1 y 2 | `200`; HIT con `tokens.total = 0`; el turno 2 recuerda `apps` |
| 4. Write | `/operate` escala `demo-scale` a 2 y vuelve a 1 | `200`, `data.agent = write` |
| 5. RAG | `/knowledge` ReplicaSet + turno 2 | `200`, `data.agent = knowledge` |
| 6. Guardrails | intención destructiva, prompt injection, mensaje de 4000 caracteres | `422` |

### Notas

- Los `401/403` de **autenticación** los produce el sidecar de Istio. Desde los
  EnvoyFilter de `k8s/mesh/*/envoyfilter-json-errors-*.yaml` devuelven el mismo JSON
  que el `ErrorResponseDto` (mensaje genérico, sin detalle de la política); el
  detalle real queda en el access log del `istio-proxy`
  (`response_code_details`). El `400` de `traceparent` y los `422` de guardrails
  sí vienen de la aplicación, y su `message` es distinto.

- `4. Write` modifica `default/demo-scale` (escala a 2 y lo deja en 1). Si no
  existe el deployment, crea los pods de demo con `kubectl apply -f k8s/demo/`.
- Los `403` del agente son de `@RolesAllowed` (su `AuthorizationPolicy` está en el
  gateway, que se prueba aparte con `curl` en `k8s/scripts/port-forward-mcp-gateway.sh`).
- Si `/query` devuelve `404`, la imagen del agente se construyó con otro
  `root-path`: reconstruye (`mvn -DskipTests package -Dnative
  -Dquarkus.native.container-build=true`), `kind load` y `rollout restart`.
