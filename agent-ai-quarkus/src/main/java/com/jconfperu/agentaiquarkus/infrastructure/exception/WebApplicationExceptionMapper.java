package com.jconfperu.agentaiquarkus.infrastructure.exception;

import com.jconfperu.agentaiquarkus.domain.dto.ErrorResponseDto;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import java.util.List;

/**
 * Exception mapper que traduce cualquier {@link WebApplicationException} (por
 * ejemplo {@code NotFoundException} o {@code BadRequestException}) a un
 * {@link ErrorResponseDto}, conservando el código HTTP original.
 * <p>
 * Es necesario tenerlo: sin él, estas excepciones acabarían en el mapper genérico
 * y se devolverían como {@code 500}.
 */
@Provider
public class WebApplicationExceptionMapper implements ExceptionMapper<WebApplicationException> {

    @Context
    UriInfo uriInfo;

    @Override
    public Response toResponse(WebApplicationException exception) {
        Response original = exception.getResponse();
        int status = original == null
                ? Response.Status.INTERNAL_SERVER_ERROR.getStatusCode()
                : original.getStatus();

        String error = original == null
                ? Response.Status.INTERNAL_SERVER_ERROR.getReasonPhrase()
                : original.getStatusInfo().getReasonPhrase();

        String message = exception.getMessage();
        if (message == null || message.isBlank()) {
            message = error;
        }

        return Response.status(status)
                .entity(ErrorResponseDto.of(status, error, message, path(), List.of()))
                .build();
    }

    /**
     * @return la ruta solicitada, o {@code null} si no está disponible
     */
    private String path() {
        return uriInfo == null ? null : uriInfo.getPath();
    }
}
