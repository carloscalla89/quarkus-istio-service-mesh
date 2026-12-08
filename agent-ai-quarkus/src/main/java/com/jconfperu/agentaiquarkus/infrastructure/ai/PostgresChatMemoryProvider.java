package com.jconfperu.agentaiquarkus.infrastructure.ai;

import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import com.jconfperu.agentaiquarkus.infrastructure.output.persistence.PanacheChatMemoryStore;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Proveedor de memoria conversacional respaldado por PostgreSQL. La ventana de
 * mensajes por conversación se controla con {@code app.chat-memory.window-size}.
 * <p>
 * Es el único bean {@link ChatMemoryProvider}, así que Quarkus LangChain4j lo usa
 * automáticamente para todos los {@code @AiService}.
 */
@ApplicationScoped
public class PostgresChatMemoryProvider implements ChatMemoryProvider {

    private final PanacheChatMemoryStore store;
    private final int windowSize;

    @Inject
    public PostgresChatMemoryProvider(PanacheChatMemoryStore store,
                                      @ConfigProperty(name = "app.chat-memory.window-size", defaultValue = "20")
                                      int windowSize) {
        this.store = store;
        this.windowSize = windowSize;
    }

    @Override
    public ChatMemory get(Object memoryId) {
        return MessageWindowChatMemory.builder()
                .id(memoryId)
                .maxMessages(windowSize)
                .chatMemoryStore(store)
                .build();
    }
}
