# Workloads: Deployments, ReplicaSets y escalado

Un **Deployment** describe el estado deseado de una aplicación sin estado: la
imagen, el número de réplicas y la estrategia de actualización. Kubernetes crea un
**ReplicaSet** que mantiene el número de Pods y reemplaza los que fallan.

- **Escalar** un Deployment cambia `spec.replicas`; el ReplicaSet crea o elimina
  Pods hasta converger. El estado real se ve en `status.replicas` y
  `status.readyReplicas`.
- **RollingUpdate** (por defecto) reemplaza Pods gradualmente; `maxSurge` y
  `maxUnavailable` controlan el ritmo. `Recreate` detiene todo antes de actualizar.
- **Rollback**: `kubectl rollout undo deployment/<nombre>` vuelve a la revisión
  anterior. `kubectl rollout status` muestra el progreso.

Otros workloads:

- **StatefulSet**: identidad y almacenamiento estables por réplica (bases de datos,
  colas). Los Pods se crean en orden y conservan su nombre (`-0`, `-1`).
- **DaemonSet**: un Pod por nodo (agentes de logs, red, métricas).
- **Job / CronJob**: ejecuciones puntuales o programadas; el Pod termina en
  `Succeeded` o `Failed`.

Buenas prácticas: fijar `resources.requests`/`limits`, definir *readiness* y
*liveness probes*, y evitar `latest` en producción.
