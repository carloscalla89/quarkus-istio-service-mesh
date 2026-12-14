package com.jconfperu.agentaiquarkus.application;

import jakarta.enterprise.context.RequestScoped;
import lombok.Getter;
import lombok.Setter;

/**
 * Estado de la petición en curso: datos de la petición y de trazabilidad. Vive
 * exactamente lo que dura la petición, así que no hay que limpiarlo entre llamadas.
 * <p>
 * Vive en {@code application} y no en {@code domain} (que no puede llevar
 * anotaciones de framework) ni en {@code infrastructure}. No depende de slf4j: el
 * MDC es un asunto de logging y se queda en el filtro.
 */
@RequestScoped
@Getter
@Setter
public class RequestContext {

    private String traceId;
    private String spanId;
    private String parentId;
    private String method;
    private String rootPath;
    private String path;
    private String endpoint;
    /**
     * Header {@code traceparent} crudo. Se guarda para propagarlo a otros canales;
     * no se loguea.
     */
    private String traceparent;
    /**
     * Header {@code Authorization} crudo. Se guarda para reenviar el mismo token a
     * un servicio externo; nunca se loguea.
     */
    private String authorization;
    /**
     * Usuario autenticado por la malla. No se valida la firma aquí: la identidad
     * llega en el header {@code x-jwt-payload} que inyecta el sidecar de Istio
     * después de verificar el JWT con {@code RequestAuthentication}.
     */
    private String username;
    private long startNanos;

    /**
     * @return la duración de la petición en milisegundos, o {@code 0} si el filtro
     *         todavía no fijó el inicio (por ejemplo, en una petición abortada)
     */
    public long durationMs() {
        return startNanos == 0L ? 0L : (System.nanoTime() - startNanos) / 1_000_000;
    }
}
