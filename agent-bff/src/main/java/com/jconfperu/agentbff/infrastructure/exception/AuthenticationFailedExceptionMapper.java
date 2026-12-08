package com.jconfperu.agentbff.infrastructure.exception;

import com.jconfperu.agentbff.domain.dto.ErrorResponseDto;

import io.quarkus.security.AuthenticationFailedException;
import jakarta.annotation.Priority;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
@Priority(1)
public class AuthenticationFailedExceptionMapper
        extends SecurityExceptionMapperSupport
        implements ExceptionMapper<AuthenticationFailedException> {

    @Override
    public Response toResponse(AuthenticationFailedException exception) {
        return errorResponse(Response.Status.UNAUTHORIZED,
                "Authentication failed: the token is missing, expired or invalid");
    }
}
