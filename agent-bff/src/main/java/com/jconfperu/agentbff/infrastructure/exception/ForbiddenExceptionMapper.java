package com.jconfperu.agentbff.infrastructure.exception;

import com.jconfperu.agentbff.domain.dto.ErrorResponseDto;

import io.quarkus.security.ForbiddenException;
import jakarta.annotation.Priority;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
@Priority(1)
public class ForbiddenExceptionMapper
        extends SecurityExceptionMapperSupport
        implements ExceptionMapper<ForbiddenException> {

    @Override
    public Response toResponse(ForbiddenException exception) {
        return errorResponse(Response.Status.FORBIDDEN,
                "Access denied: the authenticated user does not have the required role");
    }
}
