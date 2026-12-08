# ErrImagePull e ImagePullBackOff

`ErrImagePull` indica que el kubelet intentó descargar la imagen del contenedor y
falló. `ImagePullBackOff` es el estado de espera con reintentos crecientes que
sigue a ese fallo. En este caso el contenedor **nunca arranca**, así que no hay
logs de aplicación: la evidencia está en los **eventos** y en el estado del Pod.

Causas habituales:

- Nombre o etiqueta (tag) de imagen inexistente.
- Registro privado sin `imagePullSecrets` o con credenciales caducadas.
- Error de red o DNS del nodo hacia el registro.
- Límite de descargas (rate limit) del registro.
- Arquitectura incompatible de la imagen.

Cómo diagnosticarlo:

1. `kubectl describe pod <pod>` → eventos `Failed` / `Back-off pulling image`.
2. `kubectl get events -n <ns> --field-selector involvedObject.name=<pod>`.
3. Verificar la referencia exacta de la imagen y el acceso al registro.
4. Si es privado, revisar el Secret de tipo `docker-registry`.

No pierdas tiempo buscando logs: en `ImagePullBackOff` no existen. La herramienta
correcta es consultar eventos (`events_list`) o el estado del Pod (`pods_get`).

En la demo, `app-image-error` apunta a `registry.example.com/ghost-app:9.9.9`,
que no existe, para mostrar este caso.
