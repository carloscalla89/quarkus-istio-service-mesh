package com.jconfperu.agentbff.infrastructure.input.rest;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

/**
 * Health del BFF (permitido sin token). Lo usan las probes de Kubernetes y
 * Cloud Run.
 */
@Path("/healthz")
public class HealthResource {

    /**
     * @return {@code ok} si el proceso está vivo
     */
    @GET
    @Produces(MediaType.TEXT_PLAIN)
    public String health() {
        return "ok";
    }
}
