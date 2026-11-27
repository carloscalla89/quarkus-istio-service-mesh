package com.jconfperu.agentaiquarkus.application;

import com.jconfperu.agentaiquarkus.domain.dto.AgentOperateRequestDto;
import com.jconfperu.agentaiquarkus.domain.dto.AgentResponseDto;
import com.jconfperu.agentaiquarkus.domain.model.AgentMessage;
import com.jconfperu.agentaiquarkus.domain.service.WriteAgentPort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.jwt.JsonWebToken;

/**
 * Caso de uso de OPERACIÓN: valida la confirmación explícita del usuario y
 * enruta la petición al agente de escritura. Registra una traza de auditoría con
 * el usuario autenticado y el traceparent para poder correlacionar la mutación.
 */
@ApplicationScoped
@Slf4j
public class OperateAgentUseCase {

    private final WriteAgentPort writeAgent;
    private final JsonWebToken jwt;

    @Inject
    public OperateAgentUseCase(WriteAgentPort writeAgent, JsonWebToken jwt) {
        this.writeAgent = writeAgent;
        this.jwt = jwt;
    }

    /**
     * Ejecuta una operación de escritura sobre el clúster.
     *
     * @param request DTO con el mensaje y la confirmación explícita
     * @return la respuesta del agente de escritura
     * @throws BadRequestException si {@code confirm} no es {@code true}
     */
    public AgentResponseDto operate(AgentOperateRequestDto request) {
        // Human-in-the-loop: la mutación exige confirmación explícita del cliente.
        if (!Boolean.TRUE.equals(request.confirm())) {
            throw new BadRequestException("The operation requires 'confirm: true' to be executed");
        }

        // Auditoría: quién opera, con qué traza. El token nunca se loguea.
        log.info("Operación de escritura solicitada por el usuario '{}'", jwt.getName());

        AgentMessage message = new AgentMessage(request.message());
        String answer = writeAgent.operate(message.content());
        return new AgentResponseDto("write", answer);
    }
}
