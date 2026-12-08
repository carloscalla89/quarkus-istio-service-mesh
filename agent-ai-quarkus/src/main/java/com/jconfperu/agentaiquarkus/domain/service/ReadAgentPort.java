package com.jconfperu.agentaiquarkus.domain.service;

/**
 * Puerto de SALIDA del dominio para el agente de LECTURA. El caso de uso lo
 * invoca sin conocer quién lo implementa; en infraestructura lo implementa el
 * {@code @AiService} conectado al servidor MCP de solo lectura.
 */
public interface ReadAgentPort {

    /**
     * Consulta el clúster en modo solo lectura y devuelve una respuesta en
     * lenguaje natural.
     *
     * @param memoryId identificador de la memoria conversacional (usuario:conversación)
     * @param prompt   petición del usuario
     * @return la respuesta generada por el modelo
     */
    String answer(String memoryId, String prompt);
}
