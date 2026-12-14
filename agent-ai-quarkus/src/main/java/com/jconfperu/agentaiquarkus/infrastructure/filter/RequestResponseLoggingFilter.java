package com.jconfperu.agentaiquarkus.infrastructure.filter;

import com.jconfperu.agentaiquarkus.application.RequestContext;
import com.jconfperu.agentaiquarkus.domain.dto.ErrorResponseDto;
import com.jconfperu.agentaiquarkus.infrastructure.security.MeshIdentityParser;
import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.container.PreMatching;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.slf4j.MDC;

import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Filtro de entrada y salida que exige el header {@code traceparent} (W3C Trace
 * Context) y registra el ciclo completo de la petición.
 * <p>
 * Además de loguear, llena el {@link RequestContext} con los datos de la petición,
 * incluidos el header {@code traceparent} crudo y el header {@code Authorization}
 * que un adaptador de salida puede reenviar. El token nunca se registra en el log.
 * <p>
 * La trazabilidad se propaga de forma nativa: el {@code trace_id} y el
 * {@code parent_id} vienen del header recibido, y para esta petición se genera un
 * {@code span_id} nuevo. Así el MDC queda consistente sin acoplar el filter a un SDK
 * de telemetría concreto; si en el despliegue se añade OpenTelemetry, convergen
 * sobre los mismos campos W3C.
 */
@PreMatching
@Priority(Priorities.USER - 100)
@Provider
@Slf4j
public class RequestResponseLoggingFilter implements ContainerRequestFilter, ContainerResponseFilter {

    public static final String TRACEPARENT_HEADER = "traceparent";

    /**
     * Se salta el filtro en las rutas de infraestructura de Quarkus (salud,
     * métricas, openapi, dev-ui), que no forman parte del contrato de negocio.
     */
    private static final String[] NON_BUSINESS_PREFIXES = {"/q/", "/internal/"};


    private final RequestContext requestContext;
    private final MeshIdentityParser identityParser;
    private final boolean requireMeshIdentity;

    @Inject
    public RequestResponseLoggingFilter(RequestContext requestContext,
                                        MeshIdentityParser identityParser,
                                        @ConfigProperty(name = "app.security.require-mesh-identity",
                                                defaultValue = "true") boolean requireMeshIdentity) {
        this.requestContext = requestContext;
        this.identityParser = identityParser;
        this.requireMeshIdentity = requireMeshIdentity;
    }

    @Override
    public void filter(ContainerRequestContext request) {
        String path = path(request);
        if (isNonBusinessPath(path)) {
            return;
        }

        Optional<Traceparent> parsed = Traceparent.parse(request.getHeaderString(TRACEPARENT_HEADER));
        if (parsed.isEmpty()) {
            // En un filtro @PreMatching la respuesta se aborta antes de resolver la
            // ruta, así que no pasan los exception mappers: el ErrorResponseDto se
            // construye aquí para que el formato sea el mismo que en el resto de la API.
            request.abortWith(Response
                    .status(Response.Status.BAD_REQUEST)
                    .entity(ErrorResponseDto.of(
                            Response.Status.BAD_REQUEST.getStatusCode(),
                            Response.Status.BAD_REQUEST.getReasonPhrase(),
                            "Missing or invalid 'traceparent' header",
                            path,
                            List.of()))
                    .build());
            return;
        }

        Traceparent traceparent = parsed.get();
        // La autenticación la resuelve la malla: el sidecar valida el JWT y deja el
        // payload ya verificado en x-jwt-payload. Aquí NO se comprueba la firma;
        // solo se exige identidad, que es la prueba de que la petición pasó por el
        // RequestAuthentication/AuthorizationPolicy del pod.
        String username = identityParser
                .username(request.getHeaderString(MeshIdentityParser.PAYLOAD_HEADER))
                .orElse(null);
        if (username == null && requireMeshIdentity) {
            request.abortWith(Response
                    .status(Response.Status.UNAUTHORIZED)
                    .entity(ErrorResponseDto.of(
                            Response.Status.UNAUTHORIZED.getStatusCode(),
                            Response.Status.UNAUTHORIZED.getReasonPhrase(),
                            "Missing authenticated identity: the request did not go through the mesh",
                            path,
                            List.of()))
                    .build());
            return;
        }
        // El span de esta petición genera un id propio; el trace_id y parent_id
        // continúan la cadena de propagación del llamador.
        String traceId = traceparent.traceId();
        String spanId = newSpanId();
        String parentId = traceparent.parentId();

        String rootPath = rootPath(request);
        requestContext.setTraceId(traceId);
        requestContext.setSpanId(spanId);
        requestContext.setParentId(parentId);
        // Se conservan los headers crudos para reenviarlos; nunca se loguean.
        requestContext.setTraceparent(request.getHeaderString(TRACEPARENT_HEADER));
        requestContext.setAuthorization(request.getHeaderString(HttpHeaders.AUTHORIZATION));
        requestContext.setUsername(username);
        requestContext.setMethod(request.getMethod());
        requestContext.setRootPath(rootPath);
        requestContext.setPath(path);
        requestContext.setEndpoint(endpoint(rootPath, path));
        requestContext.setStartNanos(System.nanoTime());

        MDC.put(TraceMdcKeys.TRACE_ID, traceId);
        MDC.put(TraceMdcKeys.SPAN_ID, spanId);
        MDC.put(TraceMdcKeys.PARENT_ID, parentId);

        log.info("[START] - REQUEST: method={}, rootPath={}, path={}, endpoint={}",
                requestContext.getMethod(), rootPath, path, requestContext.getEndpoint());
    }

    @Override
    public void filter(ContainerRequestContext request, ContainerResponseContext response) {
        if (requestContext.getTraceId() == null) {
            // Petición a rutas no de negocio: no hay nada que limpiar.
            return;
        }
        try {
            int status = response.getStatus();
            long durationMs = requestContext.durationMs();
            if (status >= 200 && status < 400) {
                log.info("[END] - RESPONSE: statusCode={}, duration={}ms", status, durationMs);
            } else {
                log.error("[END] - RESPONSE: statusCode={}, duration={}ms", status, durationMs);
            }
        } finally {
            // El MDC es por hilo: se limpia para no contaminar la siguiente petición.
            MDC.remove(TraceMdcKeys.TRACE_ID);
            MDC.remove(TraceMdcKeys.SPAN_ID);
            MDC.remove(TraceMdcKeys.PARENT_ID);
        }
    }

    /**
     * Genera un {@code span_id} nuevo de 16 dígitos hex en minúsculas.
     *
     * @return el identificador de span recién generado
     */
    private static String newSpanId() {
        byte[] bytes = new byte[8];
        ThreadLocalRandom.current().nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    /**
     * En la fase de pre-matching el {@code UriInfo} todavía no tiene la ruta
     * resuelta, así que se usa la URI de la petición como respaldo.
     */
    private static String path(ContainerRequestContext request) {
        try {
            return request.getUriInfo().getPath();
        } catch (RuntimeException e) {
            return request.getUriInfo().getRequestUri().getPath();
        }
    }

    /**
     * Root path de la aplicación ({@code quarkus.http.root-path}). Se toma de la URI
     * base de la petición en lugar de inyectar la configuración, así siempre refleja
     * el valor vigente. Devuelve {@code "/"} si se sirve en la raíz.
     */
    private static String rootPath(ContainerRequestContext request) {
        String basePath = request.getUriInfo().getBaseUri().getPath();
        if (basePath == null || basePath.isEmpty()) {
            return "/";
        }
        return basePath.length() > 1 && basePath.endsWith("/")
                ? basePath.substring(0, basePath.length() - 1)
                : basePath;
    }

    /**
     * Endpoint tal como lo ve el cliente: el root path más el path del recurso.
     * {@code UriInfo.getPath()} no incluye el root path, por eso hay que unirlos.
     *
     * @param rootPath root path ya normalizado (sin barra final)
     * @param path     path del recurso
     * @return la ruta completa de la petición
     */
    private static String endpoint(String rootPath, String path) {
        String normalizedPath = path.startsWith("/") ? path : "/" + path;
        return "/".equals(rootPath) ? normalizedPath : rootPath + normalizedPath;
    }

    /**
     * Indica si la ruta es de infraestructura (salud, métricas, o el refresh interno
     * del snapshot) y no debe exigir {@code traceparent}.
     *
     * @param path ruta de la petición
     * @return {@code true} si no es una ruta de negocio
     */
    private static boolean isNonBusinessPath(String path) {
        for (String prefix : NON_BUSINESS_PREFIXES) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
