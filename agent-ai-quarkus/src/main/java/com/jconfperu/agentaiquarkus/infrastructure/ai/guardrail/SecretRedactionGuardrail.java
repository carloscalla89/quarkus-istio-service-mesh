package com.jconfperu.agentaiquarkus.infrastructure.ai.guardrail;

import dev.langchain4j.guardrail.OutputGuardrail;
import dev.langchain4j.guardrail.OutputGuardrailRequest;
import dev.langchain4j.guardrail.OutputGuardrailResult;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Guardrail de SALIDA: redacta secretos que el modelo pudiera devolver (JWT,
 * claves de API, contraseñas, kubeconfig). La respuesta se reemplaza por
 * {@code [REDACTED]} en lugar de bloquearla, para no romper la conversación.
 */
@ApplicationScoped
public class SecretRedactionGuardrail implements OutputGuardrail {

    private static final List<Pattern> PATTERNS = List.of(
            // JWT (header.payload.signature)
            Pattern.compile("eyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}"),
            // Neon / AWS / API keys típicas
            Pattern.compile("npg_[A-Za-z0-9]{8,}"),
            Pattern.compile("AKIA[0-9A-Z]{16}"),
            // clave: valor para campos sensibles
            Pattern.compile("(?i)(password|passwd|secret|token|api[_-]?key)(\\s*[:=]\\s*)\\S+"));

    @Override
    public OutputGuardrailResult validate(OutputGuardrailRequest request) {
        String text = request.responseFromLLM().aiMessage().text();
        if (text == null || text.isBlank()) {
            return success();
        }

        String redacted = text;
        for (Pattern pattern : PATTERNS) {
            redacted = pattern.matcher(redacted).replaceAll("[REDACTED]");
        }

        return redacted.equals(text) ? success() : successWith(redacted);
    }
}
