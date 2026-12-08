# Pods y fases

Un **Pod** es la unidad mínima desplegable en Kubernetes: uno o más contenedores
que comparten red y almacenamiento. Su ciclo de vida pasa por fases visibles en
`status.phase`:

- **Pending**: el Pod fue aceptado por el API server, pero al menos un contenedor
  aún no se ha creado (por ejemplo, esperando scheduling o descarga de imagen).
- **Running**: el Pod se asignó a un nodo y todos sus contenedores están creados;
  al menos uno está corriendo o arrancando.
- **Succeeded**: todos los contenedores terminaron correctamente (habitual en Jobs).
- **Failed**: algún contenedor terminó con error y no se reiniciará.
- **Unknown**: no se pudo obtener el estado del Pod (problema de comunicación).

Dentro de cada contenedor, `status.containerStatuses[].state` puede ser:

- **Waiting**: el contenedor aún no arranca. El campo `reason` es clave
  (`ContainerCreating`, `ImagePullBackOff`, `CrashLoopBackOff`).
- **Running**: el proceso está en ejecución.
- **Terminated**: el proceso terminó; importan `reason` y `exitCode`.
  El estado anterior queda en `lastState.terminated`.

`restartPolicy` (Always por defecto) decide si el kubelet reinicia el contenedor
tras una salida; con `Never` o `OnFailure` el comportamiento cambia.

Diagnóstico rápido: `kubectl get pods -n <ns>`, `kubectl describe pod <pod>` y
`kubectl get events -n <ns>`.
