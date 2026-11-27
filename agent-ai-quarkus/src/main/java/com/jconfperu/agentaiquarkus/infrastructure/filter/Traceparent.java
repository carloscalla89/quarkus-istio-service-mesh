package com.jconfperu.agentaiquarkus.infrastructure.filter;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Header {@code traceparent} del estándar W3C Trace Context ya validado. Formato:
 * {@code version-traceId-parentId-flags}, por ejemplo
 * {@code 00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01}.
 *
 * @param version  versión del formato (2 dígitos hex)
 * @param traceId  identificador de la traza completa (32 dígitos hex)
 * @param parentId identificador del span de quien invoca (16 dígitos hex)
 * @param flags    flags de la traza (2 dígitos hex; el bit menos significativo es "sampled")
 */
public record Traceparent(String version, String traceId, String parentId, String flags) {

    /**
     * Formato del header. Se exige hex en minúsculas, tal como pide el estándar.
     */
    private static final Pattern PATTERN =
            Pattern.compile("^([0-9a-f]{2})-([0-9a-f]{32})-([0-9a-f]{16})-([0-9a-f]{2})$");

    private static final String ALL_ZEROS_TRACE_ID = "00000000000000000000000000000000";
    private static final String ALL_ZEROS_PARENT_ID = "0000000000000000";
    private static final String FORBIDDEN_VERSION = "ff";

    /**
     * Valida y parsea el header {@code traceparent}.
     *
     * @param header valor recibido; puede ser {@code null}
     * @return el header parseado, o vacío si falta o no cumple el estándar
     */
    public static Optional<Traceparent> parse(String header) {
        if (header == null || header.isBlank()) {
            return Optional.empty();
        }

        Matcher matcher = PATTERN.matcher(header.trim());
        if (!matcher.matches()) {
            return Optional.empty();
        }

        String version = matcher.group(1);
        String traceId = matcher.group(2);
        String parentId = matcher.group(3);
        String flags = matcher.group(4);

        // Reglas adicionales del estándar que la regex por sí sola no cubre.
        if (FORBIDDEN_VERSION.equals(version)
                || ALL_ZEROS_TRACE_ID.equals(traceId)
                || ALL_ZEROS_PARENT_ID.equals(parentId)) {
            return Optional.empty();
        }

        return Optional.of(new Traceparent(version, traceId, parentId, flags));
    }
}
