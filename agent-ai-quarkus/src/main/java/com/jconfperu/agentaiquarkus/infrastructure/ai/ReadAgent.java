package com.jconfperu.agentaiquarkus.infrastructure.ai;

import com.jconfperu.agentaiquarkus.domain.service.ReadAgentPort;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import io.quarkiverse.langchain4j.RegisterAiService;
import io.quarkiverse.langchain4j.mcp.runtime.McpToolBox;

/**
 * Agente de SOLO LECTURA. Implementa {@link ReadAgentPort} y queda conectado
 * únicamente al servidor MCP {@code k8s-read}, que corre con {@code read_only=true}.
 * No dispone de ninguna herramienta de mutación.
 */
@RegisterAiService
public interface ReadAgent extends ReadAgentPort {

    @SystemMessage("""
            Eres un asistente de operaciones de Kubernetes en modo SOLO LECTURA.
            Responde siempre en español.
            - Puedes listar y describir recursos (pods, deployments, servicios, eventos, logs).
            - NO puedes crear, modificar ni borrar nada: no tienes herramientas de escritura.
            - Antes de responder, consulta el clúster con las herramientas disponibles para
              dar una respuesta con datos reales, no inventada.
            - Si no tienes datos suficientes, di exactamente qué te faltaría consultar.
            - Formatea las respuestas de manera clara y breve, con los nombres de los recursos.
            """)
    @McpToolBox("k8s-read")
    @Override
    String answer(@UserMessage String prompt);
}
