package com.jconfperu.agentaiquarkus.domain.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.quarkus.runtime.annotations.RegisterForReflection;

import java.util.List;

/**
 * Contrato de salida genérico de la API. Envuelve la respuesta de cualquier
 * endpoint en {@code data} y añade los metadatos de paginación cuando la
 * consulta los tiene.
 *
 * @param data          contenido de la respuesta; el tipo concreto depende del endpoint
 * @param statusCode    código HTTP de la respuesta, para que el cliente no dependa solo del transporte
 * @param currentPage   página devuelta (1-based); {@code null} si la respuesta no está paginada
 * @param totalPages    número total de páginas; {@code null} si la respuesta no está paginada
 * @param totalElements número total de elementos; {@code null} si la respuesta no está paginada
 */
@RegisterForReflection
@JsonInclude(JsonInclude.Include.NON_NULL)
public record GenericResponseDto<T>(
        T data,
        Integer statusCode,
        Integer currentPage,
        Integer totalPages,
        Integer totalElements) {

    /**
     * Respuesta sin paginación.
     *
     * @param statusCode código HTTP de la respuesta
     * @param data       contenido
     * @param <T>        tipo del contenido
     * @return el response genérico listo para serializar
     */
    public static <T> GenericResponseDto<T> of(int statusCode, T data) {
        return new GenericResponseDto<>(data, statusCode, null, null, null);
    }

    /**
     * Respuesta paginada.
     *
     * @param statusCode    código HTTP de la respuesta
     * @param data          contenido de la página
     * @param currentPage   página devuelta (1-based)
     * @param totalPages    número total de páginas
     * @param totalElements número total de elementos
     * @param <T>           tipo de cada elemento
     * @return el response genérico listo para serializar
     */
    public static <T> GenericResponseDto<List<T>> paged(int statusCode,
                                                        List<T> data,
                                                        int currentPage,
                                                        int totalPages,
                                                        long totalElements) {
        return new GenericResponseDto<>(data, statusCode, currentPage, totalPages, (int) totalElements);
    }
}
