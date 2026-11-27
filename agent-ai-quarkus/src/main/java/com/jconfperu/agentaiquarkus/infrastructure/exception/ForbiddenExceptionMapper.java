package com.jconfperu.agentaiquarkus.infrastructure.exception;

import com.jconfperu.agentaiquarkus.domain.dto.ErrorResponseDto;

import io.quarkus.security.ForbiddenException;
import jakarta.annotation.Priority;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/**
 * Traduce un fallo de autorización a {@code 403 Forbidden} con
 * {@link ErrorResponseDto}. Ocurre cuando el token es válido pero el rol no
 * alcanza para el endpoint.
 * <p>
 * La prioridad 1 reemplaza al mapper interno de Quarkus para conservar el
 * contrato de error del proyecto.
 */
@Provider
@Priority(1)
public class ForbiddenExceptionMapper
        extends SecurityExceptionMapperSupport
        implements ExceptionMapper<ForbiddenException> {

    @Override
    public Response toResponse(ForbiddenException exception) {
        return errorResponse(
                Response.Status.FORBIDDEN,
                "Access denied: the authenticated user does not have the required role");
    }
}
