package com.jconfperu.agentaiquarkus.domain.service;

/**
 * Puerto de SALIDA del dominio para el agente de CONOCIMIENTO (RAG). En
 * infraestructura lo implementa el {@code @AiService} que recupera fragmentos de
 * los documentos de fundamentos de Kubernetes.
 */
public interface KnowledgePort {

    /**
     * Responde una pregunta usando los documentos indexados.
     *
     * @param memoryId identificador de la memoria conversacional (usuario:conversación)
     * @param prompt   pregunta del usuario
     * @return la respuesta generada por el modelo a partir del corpus
     */
    String answer(String memoryId, String prompt);
}
