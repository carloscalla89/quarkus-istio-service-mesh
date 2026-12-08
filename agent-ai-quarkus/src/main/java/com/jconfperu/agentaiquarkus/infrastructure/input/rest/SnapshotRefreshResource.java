package com.jconfperu.agentaiquarkus.infrastructure.input.rest;

import com.jconfperu.agentaiquarkus.domain.dto.GenericResponseDto;
import com.jconfperu.agentaiquarkus.domain.service.ClusterSnapshotPort;
import jakarta.inject.Inject;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.Map;
import java.util.Optional;

/**
 * Endpoint interno para que Cloud Scheduler refresque el snapshot cuando el
 * agente escala a cero. No usa JWT de usuario: exige un token compartido
 * ({@code X-Refresh-Token}) que viaja desde Secret Manager.
 */
@Path("/internal/snapshot")
public class SnapshotRefreshResource {

    private final ClusterSnapshotPort clusterSnapshot;
    private final String refreshToken;

    @Inject
    public SnapshotRefreshResource(ClusterSnapshotPort clusterSnapshot,
                                   @ConfigProperty(name = "app.snapshot.refresh-token")
                                   Optional<String> refreshToken) {
        this.clusterSnapshot = clusterSnapshot;
        this.refreshToken = refreshToken.orElse("");
    }

    /**
     * Refresca el snapshot (llamado por Cloud Scheduler).
     *
     * @param token token compartido
     * @return 200 si se refrescó, 401 si el token no coincide
     */
    @POST
    @Path("/refresh")
    @Produces(MediaType.APPLICATION_JSON)
    public Response refresh(@HeaderParam("X-Refresh-Token") String token) {
        if (!refreshToken.isBlank() && !refreshToken.equals(token)) {
            return Response.status(Response.Status.UNAUTHORIZED).build();
        }
        clusterSnapshot.refreshNow();
        return Response.ok(GenericResponseDto.of(200, Map.of("refreshed", true))).build();
    }
}
