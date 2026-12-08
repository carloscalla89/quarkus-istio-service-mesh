package com.jconfperu.agentaiquarkus.infrastructure.ai;

import com.jconfperu.agentaiquarkus.domain.service.ReadAgentPort;
import com.jconfperu.agentaiquarkus.infrastructure.ai.guardrail.SecretRedactionGuardrail;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.guardrail.OutputGuardrails;
import io.quarkiverse.langchain4j.RegisterAiService;
import io.quarkiverse.langchain4j.mcp.runtime.McpToolBox;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Agente de SOLO LECTURA. Implementa {@link ReadAgentPort} y queda conectado
 * únicamente al servidor MCP {@code k8s-read}, que corre con {@code read_only=true}.
 * <p>
 * Tiene memoria persistente por {@code memoryId} y, además del clúster, recibe
 * contexto RAG de los documentos de fundamentos de Kubernetes (wiring opción B).
 */
@RegisterAiService(tools = ClusterSnapshotTools.class)
@ApplicationScoped
public interface ReadAgent extends ReadAgentPort {

    @SystemMessage("""
            Eres un asistente de operaciones de Kubernetes en modo SOLO LECTURA.
            Responde siempre en español.
            - Puedes listar y describir recursos (pods, deployments, servicios, eventos, logs).
            - NO puedes crear, modificar ni borrar nada: no tienes herramientas de escritura.
            - Antes de responder, consulta el clúster con las herramientas disponibles para
              dar una respuesta con datos reales, no inventada.
            - Si dispones de fragmentos de documentación, úsalos para explicar conceptos,
              pero los datos del clúster deben venir siempre de las herramientas.
            - Si no tienes datos suficientes, di exactamente qué te faltaría consultar.
            """)
    @OutputGuardrails({SecretRedactionGuardrail.class})
    @McpToolBox("k8s-read")
    @Override
    String answer(@MemoryId String memoryId, @UserMessage String prompt);
}
