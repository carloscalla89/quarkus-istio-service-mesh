package com.jconfperu.agentaiquarkus.application;

import com.jconfperu.agentaiquarkus.application.cache.ResponseCacheKey;
import com.jconfperu.agentaiquarkus.application.guardrail.RequestGuard;
import com.jconfperu.agentaiquarkus.domain.dto.AgentKnowledgeRequestDto;
import com.jconfperu.agentaiquarkus.domain.dto.AgentResponseDto;
import com.jconfperu.agentaiquarkus.domain.service.KnowledgePort;
import com.jconfperu.agentaiquarkus.domain.service.ResponseCachePort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;

/**
 * Caso de uso de CONOCIMIENTO: RAG sobre los documentos de Kubernetes, con
 * memoria por usuario/conversación y cache de respuestas.
 */
@ApplicationScoped
@Slf4j
public class KnowledgeUseCase {

    private final KnowledgePort knowledgeAgent;
    private final MemoryIdResolver memoryIdResolver;
    private final RequestGuard requestGuard;
    private final ResponseCachePort responseCache;
    private final TokenUsageRecorder tokenUsage;

    @Inject
    public KnowledgeUseCase(KnowledgePort knowledgeAgent,
                            MemoryIdResolver memoryIdResolver,
                            RequestGuard requestGuard,
                            ResponseCachePort responseCache,
                            TokenUsageRecorder tokenUsage) {
        this.knowledgeAgent = knowledgeAgent;
        this.memoryIdResolver = memoryIdResolver;
        this.requestGuard = requestGuard;
        this.responseCache = responseCache;
        this.tokenUsage = tokenUsage;
    }

    /**
     * Responde una pregunta de conocimiento.
     *
     * @param request DTO con la pregunta y la conversación
     * @return la respuesta (o del cache)
     */
    public AgentResponseDto answer(AgentKnowledgeRequestDto request) {
        requestGuard.validateRead(request.message());
        String conversationId = memoryIdResolver.conversationId(request.conversationId());
        String memoryId = memoryIdResolver.memoryId(conversationId);

        String cacheKey = ResponseCacheKey.of(memoryId, request.message());
        Optional<String> cached = responseCache.find(cacheKey);
        if (cached.isPresent()) {
            log.info("Cache HIT (conocimiento desde la BD): memoryId={}", memoryId);
            return new AgentResponseDto("knowledge", cached.get(), conversationId, "HIT",
                    AgentResponseDto.TokenUsageDto.zero());
        }

        String answer = knowledgeAgent.answer(memoryId, request.message());
        responseCache.save(cacheKey, memoryId, request.message(), answer);
        return new AgentResponseDto("knowledge", answer, conversationId, "MISS",
                AgentResponseDto.TokenUsageDto.of(tokenUsage.input(), tokenUsage.output()));
    }
}
