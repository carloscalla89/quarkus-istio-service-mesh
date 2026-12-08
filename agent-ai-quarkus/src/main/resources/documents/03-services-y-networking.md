# Services y networking

Los **Services** dan una dirección estable (ClusterIP y DNS) a un conjunto de
Pods seleccionados por etiquetas, porque las IPs de los Pods cambian.

- **ClusterIP** (por defecto): solo accesible dentro del clúster.
- **NodePort**: expone un puerto en cada nodo (rango 30000-32767).
- **LoadBalancer**: pide una IP externa al proveedor; en clústers locales (kind)
  suele quedarse en `<pending>` y se usa `port-forward`.
- **Headless** (`clusterIP: None`): no tiene IP virtual; el DNS devuelve las IPs
  de los Pods. Útil con StatefulSets (por ejemplo, Keycloak o PostgreSQL).

Conceptos relacionados:

- **Endpoints / EndpointSlices**: lista de IPs de Pods listos detrás del Service.
  Si está vacía, revisa el `selector` y las *readiness probes*.
- **Ingress**: reglas HTTP L7 (host + path) hacia Services. Requiere un controlador.
- **Gateway API**: evolución de Ingress; define `Gateway` (listener) y `HTTPRoute`
  (reglas de path/host → backendRefs). Permite rutas cross-namespace con
  `ReferenceGrant`.

Para depurar conectividad: `kubectl get svc,endpoints`, `kubectl describe svc` y
las *network policies* del namespace.
