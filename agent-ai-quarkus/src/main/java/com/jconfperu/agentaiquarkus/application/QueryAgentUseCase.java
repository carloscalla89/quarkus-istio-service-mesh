package com.jconfperu.agentaiquarkus.application;

import com.jconfperu.agentaiquarkus.application.cache.ResponseCacheKey;
import com.jconfperu.agentaiquarkus.application.guardrail.RequestGuard;
import com.jconfperu.agentaiquarkus.domain.dto.AgentQueryRequestDto;
import com.jconfperu.agentaiquarkus.domain.dto.AgentResponseDto;
import com.jconfperu.agentaiquarkus.domain.service.ReadAgentPort;
import com.jconfperu.agentaiquarkus.domain.service.ResponseCachePort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;

/**
 * Caso de uso de CONSULTA: cache de respuestas por identidad y conversación,
 * memoria persistente y agente de solo lectura.
 */
@ApplicationScoped
@Slf4j
public class QueryAgentUseCase {

    private final ReadAgentPort readAgent;
    private final MemoryIdResolver memoryIdResolver;
    private final RequestGuard requestGuard;
    private final ResponseCachePort responseCache;
    private final TokenUsageRecorder tokenUsage;

    @Inject
    public QueryAgentUseCase(ReadAgentPort readAgent,
                             MemoryIdResolver memoryIdResolver,
                             RequestGuard requestGuard,
                             ResponseCachePort responseCache,
                             TokenUsageRecorder tokenUsage) {
        this.readAgent = readAgent;
        this.memoryIdResolver = memoryIdResolver;
        this.requestGuard = requestGuard;
        this.responseCache = responseCache;
        this.tokenUsage = tokenUsage;
    }

    /**
     * Consulta el clúster en modo lectura.
     *
     * @param request DTO con el mensaje y la conversación
     * @return la respuesta del agente (o del cache)
     */
    public AgentResponseDto query(AgentQueryRequestDto request) {
        requestGuard.validateRead(request.message());
        String conversationId = memoryIdResolver.conversationId(request.conversationId());
        String memoryId = memoryIdResolver.memoryId(conversationId);

        String cacheKey = ResponseCacheKey.of(memoryId, request.message());
        Optional<String> cached = responseCache.find(cacheKey);
        if (cached.isPresent()) {
            log.info("Cache HIT (respuesta desde la BD): memoryId={}", memoryId);
            return new AgentResponseDto("read", cached.get(), conversationId, "HIT",
                    AgentResponseDto.TokenUsageDto.zero());
        }

        String answer = readAgent.answer(memoryId, request.message());
        responseCache.save(cacheKey, memoryId, request.message(), answer);
        return new AgentResponseDto("read", answer, conversationId, "MISS",
                AgentResponseDto.TokenUsageDto.of(tokenUsage.input(), tokenUsage.output()));
    }
}
