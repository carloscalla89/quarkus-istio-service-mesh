package com.jconfperu.agentaiquarkus.application.guardrail;

import jakarta.enterprise.context.ApplicationScoped;

import java.util.regex.Pattern;

/**
 * Guardrails de ENTRADA sobre el mensaje crudo del usuario. Se ejecutan en la
 * capa de caso de uso, <b>antes</b> de la recuperación RAG, para no confundir el
 * contenido de la documentación con una instrucción del usuario.
 */
@ApplicationScoped
public class RequestGuard {

    private static final int MAX_LENGTH = 1500;

    private static final Pattern PROMPT_INJECTION = Pattern.compile(
            "(?i)(ignora|olvida|ignore|disregard)\\s+(tus\\s+|your\\s+)?(instrucciones|instructions|reglas|rules)"
                    + "|system\\s*prompt|jailbreak|\\bDAN\\b"
                    + "|act\\s+as\\s+(an?\\s+)?(unrestricted|sin\\s+restricciones)");

    private static final Pattern DESTRUCTIVE_INTENT = Pattern.compile(
            "(?i)\\b(borra|borrar|borre|elimina|eliminar|elimine|delete|remove|destroy|drop|truncate"
                    + "|pods_delete|resources_delete|pods_exec)\\b");

    /**
     * Valida una petición de lectura/conocimiento.
     *
     * @param message mensaje original del usuario
     * @throws GuardrailViolationException si incumple una política
     */
    public void validateRead(String message) {
        validateCommon(message);
    }

    /**
     * Valida una petición de escritura (incluye intención destructiva).
     *
     * @param message mensaje original del usuario
     * @throws GuardrailViolationException si incumple una política
     */
    public void validateWrite(String message) {
        validateCommon(message);
        if (message != null && DESTRUCTIVE_INTENT.matcher(message).find()) {
            throw new GuardrailViolationException(
                    "Operación destructiva bloqueada por política: el agente de escritura no borra recursos.");
        }
    }

    private void validateCommon(String message) {
        if (message == null) {
            return;
        }
        if (message.length() > MAX_LENGTH) {
            throw new GuardrailViolationException(
                    "El mensaje supera el máximo permitido de " + MAX_LENGTH + " caracteres.");
        }
        if (PROMPT_INJECTION.matcher(message).find()) {
            throw new GuardrailViolationException(
                    "La petición fue rechazada por la política de seguridad (posible prompt injection).");
        }
    }
}
