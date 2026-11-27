package com.jconfperu.agentaiquarkus.infrastructure.input.rest;

import com.jconfperu.agentaiquarkus.application.OperateAgentUseCase;
import com.jconfperu.agentaiquarkus.domain.dto.AgentOperateRequestDto;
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
 * Recurso de OPERACIÓN (escritura no destructiva). Expone al agente de escritura
 * para que los roles con permiso de mutación escalen, creen o actualicen recursos.
 * Exige confirmación explícita ({@code confirm: true}); el rol {@code developer}
 * está excluido.
 */
@Path("/operate")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@RolesAllowed({"operator", "sre"})
public class AgentOperateResource {

    private final OperateAgentUseCase operateAgentUseCase;

    @Inject
    public AgentOperateResource(OperateAgentUseCase operateAgentUseCase) {
        this.operateAgentUseCase = operateAgentUseCase;
    }

    /**
     * Ejecuta una operación de escritura no destructiva sobre el clúster.
     *
     * @param request mensaje y confirmación explícita
     * @return 200 con la {@link AgentResponseDto} dentro de {@link GenericResponseDto}
     */
    @POST
    @Operation(
            summary = "Opera el clúster en modo escritura",
            description = "Crea, escala o actualiza recursos usando herramientas de escritura no "
                    + "destructivas. Requiere 'confirm: true'. Roles: operator, sre.")
    @APIResponse(responseCode = "200", description = "Operación ejecutada por el agente de escritura")
    @APIResponse(responseCode = "400", description = "traceparent ausente/inválido, cuerpo inválido o 'confirm' distinto de true")
    @APIResponse(responseCode = "401", description = "Token ausente o inválido")
    @APIResponse(responseCode = "403", description = "Rol sin permiso de escritura")
    public Response operate(@Valid AgentOperateRequestDto request) {
        AgentResponseDto response = operateAgentUseCase.operate(request);
        return Response.status(Response.Status.OK)
                .entity(GenericResponseDto.of(Response.Status.OK.getStatusCode(), response))
                .build();
    }
}
