package com.jconfperu.agentaiquarkus.infrastructure.exception;

import com.jconfperu.agentaiquarkus.domain.dto.ErrorResponseDto;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * Exception mapper de último recurso: captura cualquier excepción no controlada y
 * devuelve un {@code 500} con {@link ErrorResponseDto}. El detalle técnico se
 * registra en el log, pero no se expone al cliente. Cubre, entre otros, los fallos
 * del LLM (Gemini) o de la conexión con los servidores MCP.
 */
@Slf4j
@Provider
public class GenericExceptionMapper implements ExceptionMapper<Exception> {

    @Context
    UriInfo uriInfo;

    @Override
    public Response toResponse(Exception exception) {
        // El stacktrace completo queda en el log del servidor, nunca en la respuesta.
        log.error("Unhandled exception while processing request", exception);

        return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ErrorResponseDto.of(
                        Response.Status.INTERNAL_SERVER_ERROR.getStatusCode(),
                        Response.Status.INTERNAL_SERVER_ERROR.getReasonPhrase(),
                        "An unexpected error occurred",
                        path(),
                        List.of()))
                .build();
    }

    /**
     * @return la ruta solicitada, o {@code null} si no está disponible
     */
    private String path() {
        return uriInfo == null ? null : uriInfo.getPath();
    }
}
