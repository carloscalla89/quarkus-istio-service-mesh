package com.jconfperu.agentbff.infrastructure.exception;

import java.util.List;

import com.jconfperu.agentbff.domain.dto.ErrorResponseDto;

import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

/**
 * Base para los mappers de seguridad del BFF.
 */
abstract class SecurityExceptionMapperSupport {

    @Context
    UriInfo uriInfo;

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
