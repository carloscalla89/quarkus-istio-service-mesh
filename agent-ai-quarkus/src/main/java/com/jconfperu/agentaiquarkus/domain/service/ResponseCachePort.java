package com.jconfperu.agentaiquarkus.domain.service;

import java.util.Optional;

/**
 * Puerto de caché de respuestas del agente. Un hit evita la llamada al LLM.
 */
public interface ResponseCachePort {

    /**
     * Busca una respuesta vigente.
     *
     * @param key clave de la consulta
     * @return la respuesta cacheada, si sigue vigente
     */
    Optional<String> find(String key);

    /**
     * Guarda una respuesta.
     *
     * @param key      clave de la consulta
     * @param memoryId memoria (usuario:conversación)
     * @param question pregunta original
     * @param answer   respuesta del agente
     */
    void save(String key, String memoryId, String question, String answer);

    /**
     * Vacía el cache (se usa tras una escritura).
     */
    void clearAll();
}
