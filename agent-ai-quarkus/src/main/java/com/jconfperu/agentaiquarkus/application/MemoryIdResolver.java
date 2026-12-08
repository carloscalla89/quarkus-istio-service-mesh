package com.jconfperu.agentaiquarkus.application;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.jwt.JsonWebToken;

/**
 * Resuelve la conversación y el identificador de memoria a partir del usuario
 * autenticado. El {@code memoryId} resultante aísla la memoria por usuario/rol
 * y por conversación: {@code <usuario>:<conversationId>}.
 */
@ApplicationScoped
public class MemoryIdResolver {

    private static final String DEFAULT_CONVERSATION = "main";

    private final JsonWebToken jwt;

    @Inject
    public MemoryIdResolver(JsonWebToken jwt) {
        this.jwt = jwt;
    }

    /**
     * Normaliza el {@code conversationId} recibido.
     *
     * @param conversationId valor del DTO; puede ser {@code null} o vacío
     * @return el identificador normalizado (nunca vacío)
     */
    public String conversationId(String conversationId) {
        return conversationId == null || conversationId.isBlank()
                ? DEFAULT_CONVERSATION
                : conversationId.trim();
    }

    /**
     * Construye el identificador de memoria aislado por usuario.
     *
     * @param normalizedConversationId conversación ya normalizada
     * @return {@code usuario:conversación}
     */
    public String memoryId(String normalizedConversationId) {
        String user = jwt.getName() == null || jwt.getName().isBlank() ? "anonymous" : jwt.getName();
        return user + ":" + normalizedConversationId;
    }
}
