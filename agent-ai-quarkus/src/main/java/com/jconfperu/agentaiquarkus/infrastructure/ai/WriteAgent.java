package com.jconfperu.agentaiquarkus.infrastructure.ai;

import com.jconfperu.agentaiquarkus.domain.service.WriteAgentPort;
import com.jconfperu.agentaiquarkus.infrastructure.ai.guardrail.SecretRedactionGuardrail;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.guardrail.OutputGuardrails;
import io.quarkiverse.langchain4j.RegisterAiService;
import io.quarkiverse.langchain4j.mcp.runtime.McpToolBox;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Agente de ESCRITURA NO DESTRUCTIVA. Implementa {@link WriteAgentPort} y queda
 * conectado únicamente al servidor MCP {@code k8s-write}, que oculta las
 * herramientas destructivas. El RAG se desactiva aquí para que el agente operativo
 * se centre en la acción real y no en documentación.
 */
@RegisterAiService(retrievalAugmentor = RegisterAiService.NoRetrievalAugmentorSupplier.class)
@ApplicationScoped
public interface WriteAgent extends WriteAgentPort {

    @SystemMessage("""
            Eres un asistente de operaciones de Kubernetes con permisos de ESCRITURA NO DESTRUCTIVA.
            Responde siempre en español.
            - Puedes crear, escalar y actualizar recursos (deployments, pods, servicios, configmaps).
            - NO puedes borrar recursos: las herramientas destructivas están deshabilitadas.
            - Antes de ejecutar cualquier cambio, resume en una frase qué vas a hacer y con qué
              recursos, y luego ejecútalo con la herramienta correspondiente.
            - Si una operación falla, explica el error y sugiere el siguiente paso.
            - Confirma el resultado real devuelto por la herramienta, no asumas el estado.
            """)
    @OutputGuardrails({SecretRedactionGuardrail.class})
    @McpToolBox("k8s-write")
    @Override
    String operate(@MemoryId String memoryId, @UserMessage String prompt);
}
