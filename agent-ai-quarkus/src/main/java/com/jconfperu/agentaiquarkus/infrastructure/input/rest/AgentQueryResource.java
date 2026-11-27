package com.jconfperu.agentaiquarkus.infrastructure.input.rest;

import com.jconfperu.agentaiquarkus.application.QueryAgentUseCase;
import com.jconfperu.agentaiquarkus.domain.dto.AgentQueryRequestDto;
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
 * Recurso de CONSULTA (solo lectura). Expone al agente de lectura para que los
 * roles con permiso de observación consulten el clúster en lenguaje natural.
 */
@Path("/query")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@RolesAllowed({"developer", "operator", "sre"})
public class AgentQueryResource {

    private final QueryAgentUseCase queryAgentUseCase;

    @Inject
    public AgentQueryResource(QueryAgentUseCase queryAgentUseCase) {
        this.queryAgentUseCase = queryAgentUseCase;
    }

    /**
     * Consulta el clúster en modo solo lectura mediante el agente de lectura.
     *
     * @param request mensaje en lenguaje natural
     * @return 200 con la {@link AgentResponseDto} dentro de {@link GenericResponseDto}
     */
    @POST
    @Operation(
            summary = "Consulta el clúster en modo lectura",
            description = "Responde preguntas sobre el clúster usando solo herramientas de lectura "
                    + "(listar pods, obtener recursos, eventos y logs). Roles: developer, operator, sre.")
    @APIResponse(responseCode = "200", description = "Respuesta generada por el agente de lectura")
    @APIResponse(responseCode = "400", description = "traceparent ausente/inválido o cuerpo inválido")
    @APIResponse(responseCode = "401", description = "Token ausente o inválido")
    @APIResponse(responseCode = "403", description = "Rol sin permiso de consulta")
    public Response query(@Valid AgentQueryRequestDto request) {
        AgentResponseDto response = queryAgentUseCase.query(request);
        return Response.status(Response.Status.OK)
                .entity(GenericResponseDto.of(Response.Status.OK.getStatusCode(), response))
                .build();
    }
}
