package com.jconfperu.agentaiquarkus.application;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Resuelve la conversación y el identificador de memoria a partir del usuario
 * autenticado por la malla. El {@code memoryId} resultante aísla la memoria por
 * usuario y por conversación: {@code <usuario>:<conversationId>}.
 * <p>
 * La identidad no se obtiene validando el JWT aquí: el sidecar de Istio ya validó
 * firma e issuer y dejó el payload en {@code x-jwt-payload}; el filtro lo decodifica
 * y lo publica en {@link RequestContext}. Este resolver solo lo consume.
 */
@ApplicationScoped
public class MemoryIdResolver {

    private static final String DEFAULT_CONVERSATION = "main";

    private final RequestContext requestContext;

    @Inject
    public MemoryIdResolver(RequestContext requestContext) {
        this.requestContext = requestContext;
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
        String user = requestContext.getUsername();
        if (user == null || user.isBlank()) {
            user = "anonymous";
        }
        return user + ":" + normalizedConversationId;
    }
}
