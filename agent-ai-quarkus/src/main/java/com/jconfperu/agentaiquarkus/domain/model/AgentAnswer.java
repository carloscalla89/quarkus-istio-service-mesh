package com.jconfperu.agentaiquarkus.domain.model;

/**
 * Respuesta del dominio que devuelve el agente tras procesar el mensaje. Es la
 * contraparte de {@link AgentMessage} en el lado de salida del puerto.
 *
 * @param content texto generado por el modelo
 */
public record AgentAnswer(String content) {
}
