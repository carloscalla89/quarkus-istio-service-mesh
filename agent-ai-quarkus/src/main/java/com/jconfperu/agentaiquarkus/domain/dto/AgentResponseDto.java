package com.jconfperu.agentaiquarkus.domain.dto;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * Respuesta del agente: agente, texto, conversación, origen del cache y consumo
 * de tokens de la petición.
 *
 * @param agent          nombre lógico del agente ({@code read}, {@code write} o {@code knowledge})
 * @param answer         respuesta generada por el modelo
 * @param conversationId conversación usada para la memoria persistente
 * @param cache          {@code HIT} (0 tokens), {@code MISS} o {@code NONE} (escritura)
 * @param tokens         consumo acumulado de tokens de la petición
 */
@RegisterForReflection
public record AgentResponseDto(
        String agent,
        String answer,
        String conversationId,
        String cache,
        TokenUsageDto tokens) {

    /**
     * Consumo de tokens de una petición.
     *
     * @param input  tokens de entrada (prompt)
     * @param output tokens de salida (completion)
     * @param total  suma de ambos
     */
    @RegisterForReflection
    public record TokenUsageDto(int input, int output, int total) {

        public static TokenUsageDto zero() {
            return new TokenUsageDto(0, 0, 0);
        }

        public static TokenUsageDto of(int input, int output) {
            return new TokenUsageDto(input, output, input + output);
        }
    }
}
