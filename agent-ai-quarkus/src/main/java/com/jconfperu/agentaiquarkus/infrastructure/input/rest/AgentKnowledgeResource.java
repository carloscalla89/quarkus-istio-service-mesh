package com.jconfperu.agentaiquarkus.infrastructure.input.rest;

import com.jconfperu.agentaiquarkus.application.KnowledgeUseCase;
import com.jconfperu.agentaiquarkus.domain.dto.AgentKnowledgeRequestDto;
import com.jconfperu.agentaiquarkus.domain.dto.AgentResponseDto;
import com.jconfperu.agentaiquarkus.domain.dto.GenericResponseDto;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;

/**
 * Recurso de CONOCIMIENTO (RAG). Responde preguntas sobre los fundamentos de
 * Kubernetes usando los documentos indexados en el store vectorial.
 */
@Path("/knowledge")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@RolesAllowed({"developer", "operator", "sre"})
public class AgentKnowledgeResource {

    private final KnowledgeUseCase knowledgeUseCase;

    @Inject
    public AgentKnowledgeResource(KnowledgeUseCase knowledgeUseCase) {
        this.knowledgeUseCase = knowledgeUseCase;
    }

    /**
     * Responde una pregunta de conocimiento con RAG.
     *
     * @param request pregunta y conversación
     * @return 200 con la {@link AgentResponseDto} dentro de {@link GenericResponseDto}
     */
    @POST
    @Operation(
            summary = "Consulta la base de conocimiento de Kubernetes",
            description = "Responde preguntas sobre fundamentos de Kubernetes usando RAG sobre los "
                    + "documentos indexados. Roles: developer, operator, sre.")
    @APIResponse(responseCode = "200", description = "Respuesta generada por el agente de conocimiento")
    @APIResponse(responseCode = "400", description = "traceparent ausente/inválido o cuerpo inválido")
    @APIResponse(responseCode = "401", description = "Token ausente o inválido")
    @APIResponse(responseCode = "422", description = "Petición rechazada por un guardrail")
    public Response knowledge(@Valid AgentKnowledgeRequestDto request) {
        AgentResponseDto response = knowledgeUseCase.answer(request);
        return Response.status(Response.Status.OK)
                .entity(GenericResponseDto.of(Response.Status.OK.getStatusCode(), response))
                .build();
    }
}
