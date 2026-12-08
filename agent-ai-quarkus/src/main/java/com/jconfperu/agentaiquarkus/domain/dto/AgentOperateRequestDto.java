package com.jconfperu.agentaiquarkus.domain.dto;

import io.quarkus.runtime.annotations.RegisterForReflection;
import jakarta.validation.constraints.NotBlank;

/**
 * Cuerpo de la operación de escritura ({@code POST /operate}).
 *
 * @param message        petición en lenguaje natural para el agente de escritura
 * @param confirm        confirmación explícita del usuario; debe ser {@code true} para ejecutar
 * @param conversationId identificador de conversación para la memoria persistente
 */
@RegisterForReflection
public record AgentOperateRequestDto(
        @NotBlank(message = "el mensaje no puede estar vacío") String message,
        Boolean confirm,
        String conversationId) {
}
