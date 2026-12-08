package com.jconfperu.agentbff.domain.dto;

import io.quarkus.runtime.annotations.RegisterForReflection;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Contrato de error del BFF (mismo formato que el resto del proyecto).
 *
 * @param timestamp momento del error (UTC)
 * @param status    código HTTP
 * @param error     frase estándar
 * @param message   mensaje legible
 * @param path      ruta solicitada
 * @param errors    detalle por campo
 */
@RegisterForReflection
public record ErrorResponseDto(
        OffsetDateTime timestamp,
        int status,
        String error,
        String message,
        String path,
        List<FieldError> errors) {

    @RegisterForReflection
    public record FieldError(String field, String message) {
    }

    public static ErrorResponseDto of(int status, String error, String message, String path,
                                      List<FieldError> errors) {
        return new ErrorResponseDto(
                OffsetDateTime.now(ZoneOffset.UTC),
                status,
                error,
                message,
                path,
                errors == null ? List.of() : List.copyOf(errors));
    }
}
