package com.jconfperu.agentbff.infrastructure.input.rest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jconfperu.agentbff.domain.dto.ErrorResponseDto;
import io.quarkus.security.ForbiddenException;
import io.smallrye.common.annotation.Blocking;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.slf4j.MDC;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Capa pública del plano de datos: proxy MCP autenticado y con allowlist.
 * <p>
 * El agente (Cloud Run o in-cluster) llama a {@code /mcp/read} o {@code /mcp/write}
 * con el JWT del usuario; el BFF lo valida (permisos por path), comprueba la tool
 * y reenvía la petición al servidor MCP interno conservando el token. Los MCP
 * servers nunca se exponen directamente.
 */
@Path("/mcp")
@RequestScoped
@Blocking
@Slf4j
public class McpProxyResource {

    private static final Set<String> READ_TOOLS = Set.of(
            "pods_list", "pods_list_in_namespace", "pods_get", "pods_log", "pods_top",
            "resources_list", "resources_get", "events_list", "namespaces_list",
            "nodes_log", "nodes_top", "nodes_stats_summary", "api_resources_list");

    private static final Set<String> WRITE_TOOLS = Set.of(
            "pods_list", "pods_list_in_namespace", "pods_get", "pods_log", "pods_top",
            "resources_list", "resources_get", "events_list", "namespaces_list", "api_resources_list",
            "pods_run", "resources_create_or_update", "resources_scale");

    private static final List<String> FORWARD_REQUEST_HEADERS = List.of(
            "Authorization", "Content-Type", "Accept", "Mcp-Session-Id",
            "MCP-Protocol-Version", "Last-Event-ID", "traceparent");

    private static final List<String> FORWARD_RESPONSE_HEADERS = List.of(
            "Content-Type", "Mcp-Session-Id", "MCP-Protocol-Version");

    private final HttpClient http;
    private final ObjectMapper objectMapper;
    private final JsonWebToken jwt;
    private final String readUrl;
    private final String writeUrl;
    private final Duration timeout;

    @Inject
    public McpProxyResource(ObjectMapper objectMapper,
                            JsonWebToken jwt,
                            @ConfigProperty(name = "app.mcp.read-url") String readUrl,
                            @ConfigProperty(name = "app.mcp.write-url") String writeUrl,
                            @ConfigProperty(name = "app.mcp.timeout", defaultValue = "120s") Duration timeout) {
        this.objectMapper = objectMapper;
        this.jwt = jwt;
        this.readUrl = readUrl;
        this.writeUrl = writeUrl;
        this.timeout = timeout;
        // Runtime, no estatico: evita el objeto en el image heap del native.
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    /**
     * Proxy autenticado del MCP de lectura.
     *
     * @param body    cuerpo JSON-RPC
     * @param headers headers de la petición
     * @return respuesta del MCP interno
     */
    @POST
    @Path("/read")
    @Consumes(MediaType.WILDCARD)
    @Produces(MediaType.WILDCARD)
    public Response read(byte[] body, @Context HttpHeaders headers) {
        return proxy("read", readUrl, READ_TOOLS, body, headers, "developer", "operator", "sre");
    }

    /**
     * Proxy autenticado del MCP de escritura.
     *
     * @param body    cuerpo JSON-RPC
     * @param headers headers de la petición
     * @return respuesta del MCP interno
     */
    @POST
    @Path("/write")
    @Consumes(MediaType.WILDCARD)
    @Produces(MediaType.WILDCARD)
    public Response write(byte[] body, @Context HttpHeaders headers) {
        return proxy("write", writeUrl, WRITE_TOOLS, body, headers, "operator", "sre");
    }

    /**
     * El canal SSE subsidiario no se usa con este cliente.
     *
     * @return 405
     */
    @GET
    @Path("/read")
    public Response readGet() {
        return Response.status(Response.Status.METHOD_NOT_ALLOWED).build();
    }

    /**
     * El canal SSE subsidiario no se usa con este cliente.
     *
     * @return 405
     */
    @GET
    @Path("/write")
    public Response writeGet() {
        return Response.status(Response.Status.METHOD_NOT_ALLOWED).build();
    }

    /**
     * Termina una sesión MCP.
     *
     * @param body    cuerpo (vacío)
     * @param headers headers de la petición
     * @return respuesta del MCP interno
     */
    @DELETE
    @Path("/read")
    @Consumes(MediaType.WILDCARD)
    @Produces(MediaType.WILDCARD)
    public Response deleteRead(byte[] body, @Context HttpHeaders headers) {
        return proxy("read", readUrl, READ_TOOLS, body, headers, "developer", "operator", "sre");
    }

    /**
     * Termina una sesión MCP.
     *
     * @param body    cuerpo (vacío)
     * @param headers headers de la petición
     * @return respuesta del MCP interno
     */
    @DELETE
    @Path("/write")
    @Consumes(MediaType.WILDCARD)
    @Produces(MediaType.WILDCARD)
    public Response deleteWrite(byte[] body, @Context HttpHeaders headers) {
        return proxy("write", writeUrl, WRITE_TOOLS, body, headers, "operator", "sre");
    }

    private Response proxy(String server, String url, Set<String> allowedTools,
                           byte[] body, HttpHeaders headers, String... allowedRoles) {
        requireAny(allowedRoles);
        String user = jwt == null ? "anonymous" : jwt.getName();
        String traceId = traceId(headers.getHeaderString("traceparent"));
        MDC.put("user", user);
        MDC.put("server", server);
        MDC.put("trace_id", traceId);
        try {
            Optional<String> calledTool = calledTool(body);
            if (calledTool.isPresent() && !allowedTools.contains(calledTool.get())) {
                log.warn("Tool '{}' no permitida para el servidor '{}' (usuario {})", calledTool.get(), server, user);
                return toolNotAllowed(body, calledTool.get());
            }
            log.info("MCP proxy server={} tool={} user={} trace_id={}", server, calledTool.orElse("-"), user, traceId);

            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                    .timeout(timeout)
                    .method("POST", HttpRequest.BodyPublishers.ofByteArray(body == null ? new byte[0] : body));
            for (String name : FORWARD_REQUEST_HEADERS) {
                String value = headers.getHeaderString(name);
                if (value != null && !value.isBlank()) {
                    builder.header(name, value);
                }
            }

            HttpResponse<byte[]> upstream = http.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
            byte[] payload = upstream.body() == null ? new byte[0] : upstream.body();
            Response.ResponseBuilder response = Response.status(upstream.statusCode()).entity(payload);
            for (String name : FORWARD_RESPONSE_HEADERS) {
                upstream.headers().firstValue(name).ifPresent(value -> response.header(name, value));
            }
            return response.build();
        } catch (Exception e) {
            log.error("MCP proxy falló para el servidor '{}': {}", server, e.toString());
            return Response.status(Response.Status.BAD_GATEWAY)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(ErrorResponseDto.of(502, "Bad Gateway",
                            "MCP server '" + server + "' is unavailable", "/mcp/" + server, List.of()))
                    .build();
        } finally {
            MDC.remove("user");
            MDC.remove("server");
            MDC.remove("trace_id");
        }
    }

    private void requireAny(String... roles) {
        Set<String> allowed = Set.of(roles);
        Set<String> actual = jwt == null || jwt.getGroups() == null ? Set.of() : jwt.getGroups();
        if (actual.stream().noneMatch(allowed::contains)) {
            throw new ForbiddenException(
                    "The authenticated user does not have the required role for this MCP server");
        }
    }

    private Optional<String> calledTool(byte[] body) {
        if (body == null || body.length == 0) {
            return Optional.empty();
        }
        try {
            JsonNode node = objectMapper.readTree(body);
            if ("tools/call".equals(node.path("method").asText())) {
                String name = node.path("params").path("name").asText();
                return name.isBlank() ? Optional.empty() : Optional.of(name);
            }
        } catch (Exception e) {
            log.debug("Cuerpo MCP no parseable: {}", e.toString());
        }
        return Optional.empty();
    }

    private Response toolNotAllowed(byte[] body, String tool) {
        ObjectNode error = objectMapper.createObjectNode();
        error.put("jsonrpc", "2.0");
        try {
            JsonNode node = objectMapper.readTree(body);
            error.set("id", node.path("id"));
        } catch (Exception e) {
            error.putNull("id");
        }
        ObjectNode detail = error.putObject("error");
        detail.put("code", -32001);
        detail.put("message", "Tool '" + tool + "' is not allowed by the BFF policy");
        return Response.status(Response.Status.FORBIDDEN)
                .type(MediaType.APPLICATION_JSON)
                .entity(error.toString())
                .build();
    }

    private static String traceId(String traceparent) {
        if (traceparent == null || traceparent.isBlank()) {
            return "";
        }
        String[] parts = traceparent.split("-");
        return parts.length >= 2 ? parts[1] : "";
    }
}
