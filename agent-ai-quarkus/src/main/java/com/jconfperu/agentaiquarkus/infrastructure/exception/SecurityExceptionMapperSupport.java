package com.jconfperu.agentaiquarkus.infrastructure.exception;

import java.util.List;

import com.jconfperu.agentaiquarkus.domain.dto.ErrorResponseDto;

import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

/**
 * Base para los mappers de seguridad. Centraliza la construcción del
 * {@link ErrorResponseDto} y agrega el challenge {@code WWW-Authenticate} en los
 * {@code 401}, igual que hace Quarkus con Bearer.
 */
abstract class SecurityExceptionMapperSupport {

    @Context
    UriInfo uriInfo;

    /**
     * Arma la respuesta de error con el contrato del proyecto.
     *
     * @param status  código HTTP
     * @param message mensaje legible para el cliente
     * @return la respuesta lista para serializar
     */
    protected Response errorResponse(Response.Status status, String message) {
        Response.ResponseBuilder builder = Response.status(status)
                .entity(ErrorResponseDto.of(
                        status.getStatusCode(),
                        status.getReasonPhrase(),
                        message,
                        uriInfo == null ? null : uriInfo.getPath(),
                        List.of()));

        if (status == Response.Status.UNAUTHORIZED) {
            builder.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }

        return builder.build();
    }
}
