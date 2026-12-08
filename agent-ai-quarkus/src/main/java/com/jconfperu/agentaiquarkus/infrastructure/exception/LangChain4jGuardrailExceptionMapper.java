package com.jconfperu.agentaiquarkus.infrastructure.exception;

import com.jconfperu.agentaiquarkus.domain.dto.ErrorResponseDto;
import dev.langchain4j.guardrail.GuardrailException;
import jakarta.annotation.Priority;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * Traduce un {@link GuardrailException} de LangChain4j (por ejemplo
 * {@code InputGuardrailException}) a {@code 422} con {@link ErrorResponseDto}.
 */
@Provider
@Priority(2)
@Slf4j
public class LangChain4jGuardrailExceptionMapper implements ExceptionMapper<GuardrailException> {

    private static final int UNPROCESSABLE_ENTITY = 422;
    private static final String REASON = "Unprocessable Entity";

    @Context
    UriInfo uriInfo;

    @Override
    public Response toResponse(GuardrailException exception) {
        log.warn("Guardrail de LangChain4j bloqueó la petición: {}", exception.getMessage());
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
