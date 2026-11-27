package com.jconfperu.agentaiquarkus.infrastructure.exception;

import com.jconfperu.agentaiquarkus.domain.dto.ErrorResponseDto;

import io.quarkus.security.AuthenticationFailedException;
import jakarta.annotation.Priority;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/**
 * Traduce un fallo de autenticación a {@code 401 Unauthorized} con
 * {@link ErrorResponseDto}. Cubre el token ausente, vencido o con firma inválida.
 * <p>
 * La prioridad 1 reemplaza al mapper interno de Quarkus (prioridad 5001) para
 * que el cliente reciba el mismo contrato de error que el resto de la API.
 */
@Provider
@Priority(1)
public class AuthenticationFailedExceptionMapper
        extends SecurityExceptionMapperSupport
        implements ExceptionMapper<AuthenticationFailedException> {

    @Override
    public Response toResponse(AuthenticationFailedException exception) {
        return errorResponse(
                Response.Status.UNAUTHORIZED,
                "Authentication failed: the token is missing, expired or invalid");
    }
}
