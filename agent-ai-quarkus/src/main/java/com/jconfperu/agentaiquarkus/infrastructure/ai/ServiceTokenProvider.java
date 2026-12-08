package com.jconfperu.agentaiquarkus.infrastructure.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Obtiene un token de servicio (client_credentials) de Keycloak para las llamadas
 * MCP que no tienen un usuario en contexto (por ejemplo, el poller del snapshot).
 * En kind/local no está configurado y devuelve vacío.
 */
@ApplicationScoped
@Slf4j
public class ServiceTokenProvider {

    private final HttpClient http;
    private final String tokenUrl;
    private final String clientId;
    private final String clientSecret;
    private final ObjectMapper objectMapper;

    private volatile String token;
    private volatile Instant expiresAt = Instant.EPOCH;

    @Inject
    public ServiceTokenProvider(ObjectMapper objectMapper,
                                @ConfigProperty(name = "app.keycloak.token-url")
                                Optional<String> tokenUrl,
                                @ConfigProperty(name = "app.keycloak.client-id")
                                Optional<String> clientId,
                                @ConfigProperty(name = "app.keycloak.client-secret")
                                Optional<String> clientSecret) {
        this.objectMapper = objectMapper;
        this.tokenUrl = tokenUrl.orElse("");
        this.clientId = clientId.orElse("");
        this.clientSecret = clientSecret.orElse("");
        // Se crea en runtime: un HttpClient estatico acaba en el image heap del native.
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    /**
     * @return el header {@code Authorization} del service token, si está configurado
     */
    public Optional<String> current() {
        if (tokenUrl.isBlank() || clientId.isBlank() || clientSecret.isBlank()) {
            return Optional.empty();
        }
        if (token != null && Instant.now().isBefore(expiresAt.minusSeconds(30))) {
            return Optional.of("Bearer " + token);
        }
        synchronized (this) {
            if (token != null && Instant.now().isBefore(expiresAt.minusSeconds(30))) {
                return Optional.of("Bearer " + token);
            }
            try {
                String form = "grant_type=client_credentials"
                        + "&client_id=" + URLEncoder.encode(clientId, StandardCharsets.UTF_8)
                        + "&client_secret=" + URLEncoder.encode(clientSecret, StandardCharsets.UTF_8);
                HttpRequest request = HttpRequest.newBuilder(URI.create(tokenUrl))
                        .timeout(Duration.ofSeconds(15))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(form))
                        .build();
                HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() != 200) {
                    log.warn("Keycloak client_credentials respondió {}", response.statusCode());
                    return Optional.empty();
                }
                JsonNode json = objectMapper.readTree(response.body());
                String accessToken = json.path("access_token").asText("");
                long expiresIn = json.path("expires_in").asLong(60);
                if (accessToken.isBlank()) {
                    return Optional.empty();
                }
                token = accessToken;
                expiresAt = Instant.now().plusSeconds(expiresIn);
                log.info("Service token renovado (expira en {}s)", expiresIn);
                return Optional.of("Bearer " + accessToken);
            } catch (Exception e) {
                log.warn("No se pudo obtener el service token: {}", e.toString());
                return Optional.empty();
            }
        }
    }
}
