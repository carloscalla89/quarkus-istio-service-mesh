package com.jconfperu.agentaiquarkus.infrastructure.exception;

import com.jconfperu.agentaiquarkus.domain.dto.ErrorResponseDto;

import io.quarkus.security.UnauthorizedException;
import jakarta.annotation.Priority;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/**
 * Traduce {@link UnauthorizedException} a {@code 401 Unauthorized} con
 * {@link ErrorResponseDto}. Se lanza cuando falta la autenticación o cuando las
 * credenciales no son válidas.
 * <p>
 * La prioridad 1 reemplaza al mapper interno de Quarkus (prioridad 5001).
 */
@Provider
@Priority(1)
public class UnauthorizedExceptionMapper
        extends SecurityExceptionMapperSupport
        implements ExceptionMapper<UnauthorizedException> {

    @Override
    public Response toResponse(UnauthorizedException exception) {
        return errorResponse(
                Response.Status.UNAUTHORIZED,
                "Authentication is required to access this resource");
    }
}
