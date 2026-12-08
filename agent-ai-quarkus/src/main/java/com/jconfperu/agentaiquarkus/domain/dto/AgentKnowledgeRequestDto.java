package com.jconfperu.agentaiquarkus.domain.dto;

import io.quarkus.runtime.annotations.RegisterForReflection;
import jakarta.validation.constraints.NotBlank;

/**
 * Cuerpo de la consulta al agente de conocimiento ({@code POST /knowledge}).
 * Responde con RAG sobre los documentos de fundamentos de Kubernetes.
 *
 * @param message        pregunta en lenguaje natural
 * @param conversationId identificador de conversación para la memoria persistente
 */
@RegisterForReflection
public record AgentKnowledgeRequestDto(
        @NotBlank(message = "el mensaje no puede estar vacío") String message,
        String conversationId) {
}
