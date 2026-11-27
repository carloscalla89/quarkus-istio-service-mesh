package com.jconfperu.agentaiquarkus.domain.model;

/**
 * Mensaje del dominio que el usuario dirige al agente. Vive en {@code domain/model}
 * para que el caso de uso no dependa de la forma del DTO de entrada.
 *
 * @param content texto en lenguaje natural de la petición
 */
public record AgentMessage(String content) {
}
