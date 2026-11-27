package com.jconfperu.agentaiquarkus.domain.dto;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * Respuesta del agente: qué agente lo atendió y el texto generado.
 *
 * @param agent  nombre lógico del agente ({@code read} o {@code write})
 * @param answer respuesta generada por el modelo en lenguaje natural
 */
@RegisterForReflection
public record AgentResponseDto(String agent, String answer) {
}
