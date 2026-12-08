# Pending y FailedScheduling

Un Pod queda en **Pending** cuando el scheduler no encuentra un nodo adecuado o
el kubelet aún no puede crear sus contenedores. El evento clave es
`FailedScheduling`, con el motivo exacto.

Causas habituales:

- **Recursos insuficientes**: los `requests` de CPU/memoria no caben en ningún nodo.
- **nodeSelector / nodeAffinity**: el Pod exige etiquetas de nodo que no existen.
- **Taints y tolerations**: los nodos tienen *taints* que el Pod no tolera.
- **Pod anti-affinity** demasiado estricta o límites de topología.
- **Volúmenes**: un PVC sin bound o una zona incompatible.

Cómo diagnosticarlo:

1. `kubectl describe pod <pod>` → sección `Events` con `FailedScheduling`.
2. `kubectl get events -n <ns> --field-selector involvedObject.name=<pod>`.
3. Revisar `spec.nodeSelector`, `affinity`, `tolerations` y `resources.requests`.
4. `kubectl describe node <nodo>` para ver capacidad y taints.

En la demo, `app-pending` usa `nodeSelector: kubernetes.io/hostname:
nodo-que-no-existe`; ningún nodo cumple el selector y el scheduler lo reporta. La
herramienta correcta es consultar **eventos**, no logs (el Pod nunca arrancó).
