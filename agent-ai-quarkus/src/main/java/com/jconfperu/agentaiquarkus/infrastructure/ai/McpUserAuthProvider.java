package com.jconfperu.agentaiquarkus.infrastructure.ai;

import com.jconfperu.agentaiquarkus.application.RequestContext;
import io.quarkiverse.langchain4j.mcp.auth.McpClientAuthProvider;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.ContextNotActiveException;
import jakarta.inject.Inject;

/**
 * Propaga el JWT del usuario en curso como {@code Authorization} hacia el
 * mcp-gateway. Si no hay request (poller programado), usa un service token
 * (client_credentials).
 */
@ApplicationScoped
public class McpUserAuthProvider implements McpClientAuthProvider {

    private final RequestContext requestContext;
    private final ServiceTokenProvider serviceToken;

    @Inject
    public McpUserAuthProvider(RequestContext requestContext, ServiceTokenProvider serviceToken) {
        this.requestContext = requestContext;
        this.serviceToken = serviceToken;
    }

    @Override
    public String getAuthorization(Input input) {
        try {
            String authorization = requestContext.getAuthorization();
            if (authorization != null && !authorization.isBlank()) {
                return authorization;
            }
        } catch (ContextNotActiveException ignored) {
            // Petición fuera de un request HTTP (poller): se usa el service token.
        }
        return serviceToken.current().orElse(null);
    }
}
