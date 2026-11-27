package com.jconfperu.agentaiquarkus.domain.dto;

import io.quarkus.runtime.annotations.RegisterForReflection;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Contrato de salida genérico para cualquier error de la API. Lo devuelven los
 * exception mappers de {@code infrastructure/exception}, de modo que todos los
 * errores tienen la misma forma en JSON.
 *
 * @param timestamp momento en que se generó la respuesta de error (UTC)
 * @param status    código HTTP de la respuesta
 * @param error     frase estándar del código HTTP (por ejemplo {@code Bad Request})
 * @param message   descripción legible del error
 * @param path      ruta solicitada
 * @param errors    detalle por campo; lista vacía si no es un error de validación
 */
@RegisterForReflection
public record ErrorResponseDto(
        OffsetDateTime timestamp,
        int status,
        String error,
        String message,
        String path,
        List<FieldError> errors) {

    /**
     * Detalle de un error de validación asociado a un campo concreto.
     *
     * @param field   nombre del campo que no cumple la restricción
     * @param message mensaje de la restricción incumplida
     */
    @RegisterForReflection
    public record FieldError(String field, String message) {
    }

    /**
     * Construye la respuesta de error, sellando la marca de tiempo en UTC.
     *
     * @param status  código HTTP
     * @param error   frase estándar del código HTTP
     * @param message descripción legible del error
     * @param path    ruta solicitada
     * @param errors  detalle por campo; si es {@code null} se usa una lista vacía
     * @return la respuesta de error lista para serializar
     */
    public static ErrorResponseDto of(int status,
                                      String error,
                                      String message,
                                      String path,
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
