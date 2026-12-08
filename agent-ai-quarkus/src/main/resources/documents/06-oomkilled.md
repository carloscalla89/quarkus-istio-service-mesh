# OOMKilled y límites de memoria

`OOMKilled` significa que el contenedor fue terminado por el **OOM killer** del
kernel porque superó el límite de memoria (`resources.limits.memory`) del cgroup.
El código de salida asociado suele ser `137` (SIGKILL).

Claves para interpretarlo:

- El estado visible puede ser `CrashLoopBackOff` (por los reinicios), pero el
  motivo real está en `status.containerStatuses[].lastState.terminated.reason` =
  `OOMKilled`.
- `resources.requests.memory` es lo que se garantiza para programar el Pod;
  `limits.memory` es el techo. Superar el límite provoca el kill, no un throttle.
- Una fuga de memoria o un consumo puntual (procesar un fichero grande) pueden
  dispararlo.

Cómo diagnosticarlo:

1. `kubectl describe pod <pod>` → `Last State: Terminated, Reason: OOMKilled`.
2. `kubectl get pod <pod> -o jsonpath='{.status.containerStatuses[0].lastState.terminated.reason}'`.
3. Revisar `limits`/`requests` y el consumo real (`kubectl top pod` si hay metrics-server).
4. Ajustar el límite o corregir la aplicación.

En la demo, `app-oom` ejecuta `tail /dev/zero` con un límite de 32Mi para provocar
`OOMKilled` de forma controlada; el agente debe mirar el **último estado terminado**,
no solo el estado actual.
