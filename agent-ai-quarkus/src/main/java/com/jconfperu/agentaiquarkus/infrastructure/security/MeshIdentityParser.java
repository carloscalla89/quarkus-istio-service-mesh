package com.jconfperu.agentaiquarkus.infrastructure.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.Base64;
import java.util.Optional;

/**
 * Extrae la identidad del usuario del header {@code x-jwt-payload} que inyecta el
 * sidecar de Istio.
 * <p>
 * Es la pieza que permite que la autenticación viva en la infraestructura: el
 * {@code RequestAuthentication} de la malla valida firma e issuer del JWT y copia
 * el payload (base64url) en ese header. Aquí solo se decodifica el JSON: <b>no se
 * verifica ninguna firma</b>, porque la confianza ya la estableció la malla.
 * <p>
 * Se lee con {@link JsonNode} en vez de mapear a un DTO para no requerir reflexión
 * en la imagen native.
 */
@ApplicationScoped
public class MeshIdentityParser {

    /**
     * Header definido por {@code jwtRules.outputPayloadToHeader} en el
     * RequestAuthentication del pod.
     */
    public static final String PAYLOAD_HEADER = "x-jwt-payload";

    private final ObjectMapper objectMapper;

    @Inject
    public MeshIdentityParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * @param encodedPayload valor del header {@code x-jwt-payload} (puede ser nulo)
     * @return el nombre de usuario del token, o vacío si no hay payload decodificable
     */
    public Optional<String> username(String encodedPayload) {
        if (encodedPayload == null || encodedPayload.isBlank()) {
            return Optional.empty();
        }
        try {
            JsonNode claims = objectMapper.readTree(decode(encodedPayload));
            for (String claim : new String[]{"preferred_username", "upn", "sub"}) {
                String value = claims.path(claim).asText("");
                if (!value.isBlank()) {
                    return Optional.of(value);
                }
            }
        } catch (Exception e) {
            // Payload corrupto o recortado: se trata como "sin identidad" y el
            // filtro responde 401. Nunca se loguea el contenido del token.
            return Optional.empty();
        }
        return Optional.empty();
    }

    /**
     * @param encoded base64url (sin padding, como lo emite Envoy)
     * @return los bytes del JSON del payload
     */
    private static byte[] decode(String encoded) {
        String normalized = encoded.replace('-', '+').replace('_', '/');
        int pad = (4 - normalized.length() % 4) % 4;
        return Base64.getDecoder().decode(normalized + "=".repeat(pad));
    }
}
