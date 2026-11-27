package com.jconfperu.agentaiquarkus.application;

import com.jconfperu.agentaiquarkus.domain.dto.AgentQueryRequestDto;
import com.jconfperu.agentaiquarkus.domain.dto.AgentResponseDto;
import com.jconfperu.agentaiquarkus.domain.model.AgentMessage;
import com.jconfperu.agentaiquarkus.domain.service.ReadAgentPort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;

/**
 * Caso de uso de CONSULTA: enruta la petición al agente de solo lectura y
 * moldea la respuesta del endpoint {@code /query}.
 */
@ApplicationScoped
@Slf4j
public class QueryAgentUseCase {

    private final ReadAgentPort readAgent;

    @Inject
    public QueryAgentUseCase(ReadAgentPort readAgent) {
        this.readAgent = readAgent;
    }

    /**
     * Consulta el clúster en modo lectura.
     *
     * @param request DTO con el mensaje del usuario
     * @return la respuesta del agente de lectura
     */
    public AgentResponseDto query(AgentQueryRequestDto request) {
        // Traducción del DTO de entrada al modelo de dominio en la frontera del caso de uso.
        AgentMessage message = new AgentMessage(request.message());
        log.debug("Consultando al agente de lectura: mensaje={}", message.content());
        String answer = readAgent.answer(message.content());
        return new AgentResponseDto("read", answer);
    }
}
