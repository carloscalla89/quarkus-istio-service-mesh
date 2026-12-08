package com.jconfperu.agentaiquarkus.domain.dto;

import io.quarkus.runtime.annotations.RegisterForReflection;
import jakarta.validation.constraints.NotBlank;

/**
 * Cuerpo de la consulta al agente de lectura ({@code POST /query}).
 *
 * @param message        petición en lenguaje natural para el agente de solo lectura
 * @param conversationId identificador de conversación para la memoria persistente;
 *                       si falta se usa {@code "main"}
 */
@RegisterForReflection
public record AgentQueryRequestDto(
        @NotBlank(message = "el mensaje no puede estar vacío") String message,
        String conversationId) {
}
