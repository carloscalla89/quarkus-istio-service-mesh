# Guía de diagnóstico con el agente (MCP)

El agente consulta el clúster mediante herramientas MCP. Antes de responder debe
elegir la herramienta adecuada según el estado del Pod:

| Estado observado | Evidencia útil | Herramienta MCP |
|---|---|---|
| `Running` | estado y readiness | `pods_list_in_namespace`, `pods_get` |
| `CrashLoopBackOff` | logs del proceso y código de salida | `pods_log`, `pods_get` |
| `ImagePullBackOff` / `ErrImagePull` | eventos de pull (no hay logs) | `events_list`, `pods_get` |
| `OOMKilled` | `lastState.terminated.reason` | `pods_get` |
| `Pending` | evento `FailedScheduling` | `events_list`, `pods_get` |
| Deployment con réplicas de menos | estado del rollout y del ReplicaSet | `resources_get`, `resources_list` |

Reglas de oro del diagnóstico:

1. **Los logs no siempre existen**: si el contenedor nunca arrancó (pull, scheduling),
   la evidencia está en los eventos.
2. **El estado actual no siempre es la causa**: `CrashLoopBackOff` oculta `OOMKilled`
   en el último estado terminado.
3. **Correlaciona**: nombre del Pod + namespace + eventos recientes + logs.
4. **No inventes**: si las herramientas no devuelven un dato, dilo.

Lectura de escritura separada: el agente de lectura solo consulta; el de escritura
crea, escala y actualiza, pero no borra. Cualquier operación destructiva se bloquea
por política y por RBAC.

En la demo del JConf, los pods `app-healthy`, `app-crashloop`, `app-image-error`,
`app-oom` y `app-pending` (etiqueta `demo=jconf26`, namespace `apps`) cubren los
cinco escenarios anteriores.
