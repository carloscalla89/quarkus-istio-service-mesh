# CrashLoopBackOff

`CrashLoopBackOff` significa que un contenedor arranca, termina y el kubelet lo
reinicia una y otra vez, con un retraso creciente (exponencial). No es la causa:
es el síntoma de que el proceso no puede mantenerse en ejecución.

Causas habituales:

- Error de configuración: variables de entorno, ConfigMap/Secret ausente, fichero
  de configuración que no existe.
- Comando o *entrypoint* incorrecto que termina con código distinto de 0.
- Dependencia no disponible al arrancar (base de datos, API) sin reintentos.
- Permisos insuficientes sobre volúmenes o rutas.
- Aplicación que falla por una excepción no controlada.

Cómo diagnosticarlo:

1. `kubectl logs <pod> -n <ns>` para ver el error de la ejecución actual.
2. `kubectl logs <pod> -n <ns> --previous` para el intento anterior.
3. `kubectl describe pod <pod>` → `Last State`, `Exit Code`, eventos `BackOff`.
4. Revisar `spec.command`/`args` y las referencias a ConfigMap/Secret.

El código de salida ayuda: `1` error genérico, `137` SIGKILL (a menudo OOM o
sleep sin límites), `143` SIGTERM.

En la demo, el pod `app-crashloop` imprime un `FATAL` de configuración y sale con
código 1; el diagnóstico correcto es leer sus **logs**, no los eventos.
