package com.jconfperu.agentaiquarkus.infrastructure.ai;

import com.jconfperu.agentaiquarkus.application.TokenUsageRecorder;
import dev.langchain4j.model.chat.listener.ChatModelListener;
import dev.langchain4j.model.chat.listener.ChatModelResponseContext;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.TokenUsage;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;

/**
 * Escucha cada respuesta del modelo y suma sus tokens en el
 * {@link TokenUsageRecorder} de la petición en curso.
 */
@ApplicationScoped
@Slf4j
public class TokenUsageListener implements ChatModelListener {

    private final TokenUsageRecorder recorder;

    @Inject
    public TokenUsageListener(TokenUsageRecorder recorder) {
        this.recorder = recorder;
    }

    @Override
    public void onResponse(ChatModelResponseContext context) {
        ChatResponse response = context.chatResponse();
        TokenUsage usage = response != null && response.metadata() != null
                ? response.metadata().tokenUsage()
                : null;
        if (usage != null) {
            recorder.add(usage.inputTokenCount(), usage.outputTokenCount());
        }
    }
}
