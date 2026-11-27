package com.jconfperu.agentaiquarkus.domain.service;

/**
 * Puerto de SALIDA del dominio para el agente de ESCRITURA. En infraestructura lo
 * implementa el {@code @AiService} conectado al servidor MCP con capacidades de
 * mutación (sin herramientas destructivas).
 */
public interface WriteAgentPort {

    /**
     * Ejecuta una operación de mutación sobre el clúster y devuelve una respuesta
     * en lenguaje natural.
     *
     * @param prompt petición del usuario
     * @return la respuesta generada por el modelo
     */
    String operate(String prompt);
}
