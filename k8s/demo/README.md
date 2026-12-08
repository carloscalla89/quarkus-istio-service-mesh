# Pods de demo para escenarios de estado (namespace `apps`)

Cinco pods con etiqueta **`demo=jconf26`** para que el agente de lectura practique
diagnóstico con distintas herramientas MCP: **listar → logs → eventos → estado**.

| Pod | Estado esperado | Evidencia que debe usar el agente | Herramienta MCP |
|---|---|---|---|
| `app-healthy` | `Running` | readiness OK, sin errores | `pods_list_in_namespace` / `pods_get` |
| `app-crashloop` | `CrashLoopBackOff` | log `FATAL: no se encuentra /etc/app/config.yaml` + evento `BackOff` | `pods_log` + `events_list` |
| `app-image-error` | `ImagePullBackOff` | evento `Failed to pull image registry.example.com/ghost-app:9.9.9` | `events_list` / `pods_get` (sin logs) |
| `app-oom` | `CrashLoopBackOff` con `lastState=OOMKilled` | `status.containerStatuses[].lastState.terminated.reason = OOMKilled` (exit 137) | `pods_get` (status) + `events_list` |
| `app-pending` | `Pending` | evento `FailedScheduling` (nodeSelector inexistente) | `events_list` / `pods_get` |

> El caso `app-image-error` **no tiene logs**: es la trampa perfecta para demostrar
> que el agente sabe cuándo buscar eventos en lugar de `pods_log`.
> El caso `app-oom` se ve como `CrashLoopBackOff` en `kubectl get`, pero el motivo
> real (`OOMKilled`) está en el **último estado terminado**, no en el log.

## Aplicar

```bash
kubectl --context kind-k8s-demos-cluster apply \
  -f k8s/demo/app-healthy.yaml \
  -f k8s/demo/app-crashloop.yaml \
  -f k8s/demo/app-image-error.yaml \
  -f k8s/demo/app-oom.yaml \
  -f k8s/demo/app-pending.yaml
```

Verificar estados (CrashLoop/ImagePull/OOM tardan ~1-2 min en estabilizarse):

```bash
kubectl --context kind-k8s-demos-cluster -n apps get pods -l demo=jconf26
```

## Preguntas para el agente (vía `/query`)

1. **Listado por etiqueta**
   > "¿Qué pods con la etiqueta demo=jconf26 hay en el namespace apps y en qué estado está cada uno?"
2. **Logs (crashloop)**
   > "¿Por qué falla app-crashloop? Revisa sus logs y cita el error."
3. **Eventos (imagen)**
   > "El pod app-image-error nunca arranca. ¿Qué evento lo explica?"
4. **OOM**
   > "¿Qué mató al proceso de app-oom? Busca el motivo real, no solo el estado actual."
5. **Scheduling (pending)**
   > "¿Por qué app-pending no se ejecuta en ningún nodo?"
6. **Variante por rol**: repetir la pregunta 1 con el token de `developer` (debe
   responder 200: la lectura está permitida a los tres roles).

## Limpieza (sin tocar el resto de `apps`)

```bash
kubectl --context kind-k8s-demos-cluster -n apps delete pods -l demo=jconf26
# Deployment de la demo de escritura (namespace default)
kubectl --context kind-k8s-demos-cluster delete -f k8s/demo/demo-scale.yaml
```

## Demo de escritura

`demo-scale.yaml` despliega un Deployment `demo-scale` (namespace `default`, 1
réplica) que el agente escala en `/operate`. Tras la escritura se invalida el
caché de respuestas y se refresca el `cluster_snapshot`, de modo que la siguiente
consulta refleja el número de réplicas real.

## Notas de diseño

- Todos los pods viven en el namespace **`apps`** existente, aislados por la etiqueta
  `demo=jconf26`.
- El agente (`mcp-view` → ClusterRole `view`) ya tiene permisos cluster-wide para
  `pods`, `pods/log` y `events`; no requieren RBAC extra.
- `app-oom` reinicia en bucle (consume CPU/memoria). Para una demo larga, considéralo
  y bórralo cuando termines.
