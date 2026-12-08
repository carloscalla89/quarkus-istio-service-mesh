package com.jconfperu.agentaiquarkus.application;

import jakarta.enterprise.context.RequestScoped;

/**
 * Acumula el consumo de tokens de todas las llamadas al modelo dentro de una
 * misma petición (el tool-calling puede hacer varias). El listener de LangChain4j
 * lo alimenta y el caso de uso lo lee para devolverlo en la respuesta.
 */
@RequestScoped
public class TokenUsageRecorder {

    private int input;
    private int output;

    /**
     * Suma una llamada al modelo.
     *
     * @param promptTokens     tokens de entrada (puede ser {@code null})
     * @param completionTokens tokens de salida (puede ser {@code null})
     */
    public void add(Integer promptTokens, Integer completionTokens) {
        this.input += promptTokens == null ? 0 : promptTokens;
        this.output += completionTokens == null ? 0 : completionTokens;
    }

    public int input() {
        return input;
    }

    public int output() {
        return output;
    }

    public int total() {
        return input + output;
    }
}
