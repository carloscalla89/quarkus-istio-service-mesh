package com.jconfperu.agentaiquarkus.application;

import com.jconfperu.agentaiquarkus.application.guardrail.RequestGuard;
import com.jconfperu.agentaiquarkus.domain.dto.AgentOperateRequestDto;
import com.jconfperu.agentaiquarkus.domain.dto.AgentResponseDto;
import com.jconfperu.agentaiquarkus.domain.service.ClusterSnapshotPort;
import com.jconfperu.agentaiquarkus.domain.service.ResponseCachePort;
import com.jconfperu.agentaiquarkus.domain.service.WriteAgentPort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import lombok.extern.slf4j.Slf4j;

/**
 * Caso de uso de OPERACIÓN: valida la confirmación, aplica guardrails, ejecuta el
 * agente de escritura y luego invalida el cache y refresca el snapshot para que
 * la siguiente consulta refleje el clúster real.
 */
@ApplicationScoped
@Slf4j
public class OperateAgentUseCase {

    private final WriteAgentPort writeAgent;
    private final MemoryIdResolver memoryIdResolver;
    private final RequestGuard requestGuard;
    private final ResponseCachePort responseCache;
    private final ClusterSnapshotPort clusterSnapshot;
    private final TokenUsageRecorder tokenUsage;
    private final RequestContext requestContext;

    @Inject
    public OperateAgentUseCase(WriteAgentPort writeAgent,
                               MemoryIdResolver memoryIdResolver,
                               RequestGuard requestGuard,
                               ResponseCachePort responseCache,
                               ClusterSnapshotPort clusterSnapshot,
                               TokenUsageRecorder tokenUsage,
                               RequestContext requestContext) {
        this.writeAgent = writeAgent;
        this.memoryIdResolver = memoryIdResolver;
        this.requestGuard = requestGuard;
        this.responseCache = responseCache;
        this.clusterSnapshot = clusterSnapshot;
        this.tokenUsage = tokenUsage;
        this.requestContext = requestContext;
    }

    /**
     * Ejecuta una operación de escritura sobre el clúster.
     *
     * @param request DTO con mensaje, confirmación y conversación
     * @return la respuesta del agente de escritura
     */
    public AgentResponseDto operate(AgentOperateRequestDto request) {
        if (!Boolean.TRUE.equals(request.confirm())) {
            throw new BadRequestException("The operation requires 'confirm: true' to be executed");
        }
        requestGuard.validateWrite(request.message());

        String conversationId = memoryIdResolver.conversationId(request.conversationId());
        String memoryId = memoryIdResolver.memoryId(conversationId);
        log.info("Operación de escritura solicitada por '{}' (memoryId={})",
                requestContext.getUsername(), memoryId);

        String answer = writeAgent.operate(memoryId, request.message());

        // El clúster cambió: invalidar respuestas cacheadas y refrescar el snapshot.
        responseCache.clearAll();
        clusterSnapshot.refreshNow();

        return new AgentResponseDto("write", answer, conversationId, "NONE",
                AgentResponseDto.TokenUsageDto.of(tokenUsage.input(), tokenUsage.output()));
    }
}
