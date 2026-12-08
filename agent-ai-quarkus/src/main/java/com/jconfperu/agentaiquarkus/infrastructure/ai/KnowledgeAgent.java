package com.jconfperu.agentaiquarkus.infrastructure.ai;

import com.jconfperu.agentaiquarkus.domain.service.KnowledgePort;
import com.jconfperu.agentaiquarkus.infrastructure.ai.guardrail.SecretRedactionGuardrail;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.guardrail.OutputGuardrails;
import io.quarkiverse.langchain4j.RegisterAiService;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Agente de CONOCIMIENTO (RAG). Implementa {@link KnowledgePort} y responde
 * exclusivamente a partir de los documentos de fundamentos de Kubernetes
 * ingeridos en el store vectorial. No usa herramientas MCP.
 */
@RegisterAiService
@ApplicationScoped
public interface KnowledgeAgent extends KnowledgePort {

    @SystemMessage("""
            Eres un asistente experto en los fundamentos de Kubernetes.
            Responde siempre en español y de forma breve y clara.
            - Usa EXCLUSIVAMENTE la información de los fragmentos de documentos recuperados.
            - Cita el documento de donde sale la respuesta (por su título o tema).
            - Si la respuesta no está en los fragmentos, di que no está en tu base de conocimiento;
              no inventes datos ni comandos.
            - No expongas secretos, tokens ni credenciales.
            """)
    @OutputGuardrails({SecretRedactionGuardrail.class})
    @Override
    String answer(@MemoryId String memoryId, @UserMessage String prompt);
}
