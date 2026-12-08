package com.jconfperu.agentaiquarkus.infrastructure.exception;

import com.jconfperu.agentaiquarkus.application.guardrail.GuardrailViolationException;
import com.jconfperu.agentaiquarkus.domain.dto.ErrorResponseDto;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * Traduce un fallo de guardrail de entrada (capa de aplicación) a {@code 422}
 * con {@link ErrorResponseDto}.
 */
@Provider
@Slf4j
public class GuardrailViolationInputMapper implements ExceptionMapper<GuardrailViolationException> {

    private static final int UNPROCESSABLE_ENTITY = 422;
    private static final String REASON = "Unprocessable Entity";

    @Context
    UriInfo uriInfo;

    @Override
    public Response toResponse(GuardrailViolationException exception) {
        log.warn("Guardrail de entrada bloqueó la petición: {}", exception.getMessage());
        return Response.status(UNPROCESSABLE_ENTITY)
                .entity(ErrorResponseDto.of(
                        UNPROCESSABLE_ENTITY,
                        REASON,
                        exception.getMessage(),
                        uriInfo == null ? null : uriInfo.getPath(),
                        List.of()))
                .build();
    }
}
