package com.jconfperu.agentaiquarkus.application.cache;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Clave del cache de respuestas: hash SHA-256 de (memoryId + pregunta
 * normalizada). Incluye el usuario, así que dos roles no comparten cache.
 */
public final class ResponseCacheKey {

    private ResponseCacheKey() {
    }

    /**
     * Calcula la clave del cache.
     *
     * @param memoryId identificador de memoria (usuario:conversación)
     * @param question pregunta original
     * @return hash hex de 64 caracteres
     */
    public static String of(String memoryId, String question) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String normalized = memoryId + "|" + (question == null ? "" : question.trim().toLowerCase());
            return HexFormat.of().formatHex(digest.digest(normalized.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
