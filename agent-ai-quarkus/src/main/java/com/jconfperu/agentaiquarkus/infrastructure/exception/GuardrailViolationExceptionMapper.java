package com.jconfperu.agentaiquarkus.infrastructure.exception;

import com.jconfperu.agentaiquarkus.domain.dto.ErrorResponseDto;
import io.quarkiverse.langchain4j.runtime.aiservice.GuardrailException;
import jakarta.annotation.Priority;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * Traduce un fallo de guardrail de la extensión de Quarkus a {@code 422
 * Unprocessable Entity} con {@link ErrorResponseDto}. El mensaje de la política
 * se expone al cliente; el detalle técnico queda en el log.
 */
@Provider
@Priority(1)
@Slf4j
public class GuardrailViolationExceptionMapper implements ExceptionMapper<GuardrailException> {

    private static final int UNPROCESSABLE_ENTITY = 422;
    private static final String REASON = "Unprocessable Entity";

    @Context
    UriInfo uriInfo;

    @Override
    public Response toResponse(GuardrailException exception) {
        log.warn("Guardrail bloqueó la petición: {}", exception.getMessage());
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
