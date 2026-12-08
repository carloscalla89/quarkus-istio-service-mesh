package com.jconfperu.agentaiquarkus.infrastructure.output.persistence;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación de {@link ChatMemoryStore} sobre PostgreSQL (Neon) con Panache.
 * <p>
 * Solo persiste los mensajes de texto USER/AI/SYSTEM; los mensajes de invocación
 * de herramientas son transitorios y no forman parte del contexto conversacional
 * que queremos recordar entre turnos.
 * <p>
 * Los métodos de escritura abren una transacción propia con
 * {@link QuarkusTransaction#requiringNew()}: LangChain4j invoca el store al cerrar
 * la invocación del AI service, fuera del ciclo transaccional del request, así que
 * no se puede depender de un interceptor {@code @Transactional}.
 */
@ApplicationScoped
@Slf4j
public class PanacheChatMemoryStore implements ChatMemoryStore {

    private static final String AUGMENTATION_MARKER = "Answer using the following information:";

    private final ChatMemoryMessageRepository repository;

    @Inject
    public PanacheChatMemoryStore(ChatMemoryMessageRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<ChatMessage> getMessages(Object memoryId) {
        List<ChatMessage> messages = new ArrayList<>();
        for (ChatMemoryMessageEntity entity : repository.findByMemoryId(String.valueOf(memoryId))) {
            ChatMessage message = toChatMessage(entity);
            if (message != null) {
                messages.add(message);
            }
        }
        return messages;
    }

    @Override
    public void updateMessages(Object memoryId, List<ChatMessage> messages) {
        String id = String.valueOf(memoryId);
        QuarkusTransaction.requiringNew().run(() -> {
            repository.delete("memoryId = ?1", id);
            for (ChatMessage message : messages) {
                String content = textOf(message);
                if (content == null || content.isBlank()) {
                    continue;
                }
                ChatMemoryMessageEntity entity = new ChatMemoryMessageEntity();
                entity.memoryId = id;
                entity.messageType = message.type().name();
                entity.content = content;
                entity.createdAt = OffsetDateTime.now();
                repository.persist(entity);
            }
        });
        log.debug("Memoria '{}' actualizada ({} mensajes)", id, messages.size());
    }

    @Override
    public void deleteMessages(Object memoryId) {
        String id = String.valueOf(memoryId);
        QuarkusTransaction.requiringNew().run(() -> repository.delete("memoryId = ?1", id));
    }

    /**
     * Reconstruye el {@link ChatMessage} de LangChain4j a partir de la fila.
     *
     * @param entity fila persistida
     * @return el mensaje correspondiente, o {@code null} si el tipo no se persiste
     */
    private static ChatMessage toChatMessage(ChatMemoryMessageEntity entity) {
        return switch (entity.messageType) {
            case "USER" -> UserMessage.from(entity.content);
            case "AI" -> AiMessage.from(entity.content);
            case "SYSTEM" -> SystemMessage.from(entity.content);
            default -> null;
        };
    }

    /**
     * Extrae el texto persistible de un mensaje, o {@code null} si no aplica.
     *
     * @param message mensaje de LangChain4j
     * @return el texto, o {@code null} para tipos no persistidos / vacíos
     */
    private static String textOf(ChatMessage message) {
        return switch (message.type()) {
            case USER -> {
                UserMessage user = (UserMessage) message;
                yield stripAugmentation(user.hasSingleText() ? user.singleText() : user.contents().toString());
            }
            case AI -> {
                AiMessage ai = (AiMessage) message;
                yield ai.text();
            }
            case SYSTEM -> ((SystemMessage) message).text();
            default -> null;
        };
    }

    /**
     * Quita el contexto RAG añadido por el retriever antes de persistir el mensaje
     * del usuario. Así la memoria no arrastra documentos en cada turno (menos
     * tokens) y se guarda solo lo que escribió el usuario.
     *
     * @param text mensaje del usuario tal como lo ve el modelo
     * @return solo la pregunta original
     */
    private static String stripAugmentation(String text) {
        if (text == null) {
            return null;
        }
        int index = text.indexOf(AUGMENTATION_MARKER);
        return index >= 0 ? text.substring(0, index).stripTrailing() : text;
    }
}
