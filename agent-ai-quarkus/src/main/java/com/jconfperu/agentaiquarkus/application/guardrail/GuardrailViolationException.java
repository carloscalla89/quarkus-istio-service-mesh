package com.jconfperu.agentaiquarkus.application.guardrail;

/**
 * Se lanza cuando una petición incumple una política de entrada (guardrail).
 * El mapper la traduce a {@code 422 Unprocessable Entity}.
 */
public class GuardrailViolationException extends RuntimeException {

    public GuardrailViolationException(String message) {
        super(message);
    }
}
