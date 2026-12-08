package com.jconfperu.agentbff.infrastructure.exception;

import com.jconfperu.agentbff.domain.dto.ErrorResponseDto;

import io.quarkus.security.UnauthorizedException;
import jakarta.annotation.Priority;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
@Priority(1)
public class UnauthorizedExceptionMapper
        extends SecurityExceptionMapperSupport
        implements ExceptionMapper<UnauthorizedException> {

    @Override
    public Response toResponse(UnauthorizedException exception) {
        return errorResponse(Response.Status.UNAUTHORIZED,
                "Authentication is required to access this resource");
    }
}
