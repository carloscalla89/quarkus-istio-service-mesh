package com.jconfperu.agentaiquarkus.infrastructure.exception;

import com.jconfperu.agentaiquarkus.domain.dto.ErrorResponseDto;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import java.util.List;

/**
 * Exception mapper que traduce las violaciones de Bean Validation a un
 * {@code 400 Bad Request} con {@link ErrorResponseDto}, incluyendo el detalle de
 * cada campo inválido en {@code errors}.
 */
@Provider
public class ConstraintViolationExceptionMapper implements ExceptionMapper<ConstraintViolationException> {

    @Context
    UriInfo uriInfo;

    @Override
    public Response toResponse(ConstraintViolationException exception) {
        List<ErrorResponseDto.FieldError> errors = exception.getConstraintViolations().stream()
                .map(this::toFieldError)
                .toList();

        return Response.status(Response.Status.BAD_REQUEST)
                .entity(ErrorResponseDto.of(
                        Response.Status.BAD_REQUEST.getStatusCode(),
                        Response.Status.BAD_REQUEST.getReasonPhrase(),
                        "Request validation failed",
                        path(),
                        errors))
                .build();
    }

    /**
     * Convierte una violación en el detalle de error de su campo.
     *
     * @param violation violación detectada por Hibernate Validator
     * @return el detalle con el nombre del campo y el mensaje
     */
    private ErrorResponseDto.FieldError toFieldError(ConstraintViolation<?> violation) {
        return new ErrorResponseDto.FieldError(lastNode(violation.getPropertyPath()), violation.getMessage());
    }

    /**
     * Toma el último nodo del property path, que es el nombre del campo.
     *
     * @param path ruta de la propiedad
     * @return el nombre del campo, o {@code null} si la ruta está vacía
     */
    private static String lastNode(Path path) {
        String field = null;
        for (Path.Node node : path) {
            field = node.getName();
        }
        return field;
    }

    /**
     * @return la ruta solicitada, o {@code null} si no está disponible
     */
    private String path() {
        return uriInfo == null ? null : uriInfo.getPath();
    }
}
