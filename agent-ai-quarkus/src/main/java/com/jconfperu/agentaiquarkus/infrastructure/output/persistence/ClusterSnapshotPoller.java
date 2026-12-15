package com.jconfperu.agentaiquarkus.infrastructure.output.persistence;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jconfperu.agentaiquarkus.domain.service.ClusterSnapshotPort;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.mcp.client.McpClient;
import io.quarkiverse.langchain4j.mcp.runtime.McpClientName;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.runtime.StartupEvent;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Refresca el read-model {@code cluster_snapshot} usando las mismas tools MCP
 * del agente de lectura (MCP alimenta la base de datos). El agente luego responde
 * estados agregados desde esta tabla, sin repetir la llamada MCP.
 * <p>
 * Las tools MCP devuelven JSON estructurado ({@code {"items":[...]}}).
 */
@ApplicationScoped
@Slf4j
public class ClusterSnapshotPoller implements ClusterSnapshotPort {

    private static final Pattern LEADING_INT = Pattern.compile("^(\\d+)");

    private final McpClient readClient;
    private final ClusterSnapshotRepository repository;
    private final AgentResponseCache responseCache;
    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final Set<String> namespaces;

    @Inject
    public ClusterSnapshotPoller(@McpClientName("k8s-read") McpClient readClient,
                                 ClusterSnapshotRepository repository,
                                 AgentResponseCache responseCache,
                                 ObjectMapper objectMapper,
                                 @ConfigProperty(name = "app.snapshot.enabled", defaultValue = "true")
                                 boolean enabled,
                                 @ConfigProperty(name = "app.snapshot.namespaces",
                                         defaultValue = "apps,mcp-system,experience-interface,keycloak")
                                 String namespacesCsv) {
        this.readClient = readClient;
        this.repository = repository;
        this.responseCache = responseCache;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.namespaces = Arrays.stream(namespacesCsv.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Primera carga al arrancar para que el snapshot no esté vacío.
     *
     * @param event evento de arranque
     */
    void onStart(@Observes StartupEvent event) {
        refreshNow();
    }

    /**
     * Refresco periódico del snapshot.
     */
    @Scheduled(every = "${app.snapshot.refresh-interval:15s}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    public void scheduledRefresh() {
        if (enabled) {
            safeRefresh();
        }
    }

    /**
     * Refresco inmediato (por ejemplo, tras una escritura del agente).
     */
    @Override
    public void refreshNow() {
        if (!enabled) {
            return;
        }
        safeRefresh();
    }

    private void safeRefresh() {
        try {
            refresh();
        } catch (Exception e) {
            log.warn("No se pudo refrescar el snapshot del clúster: {}", e.toString());
        }
    }

    private void refresh() {
        String podsJson = callTool("pods_list", "{}");
        String deploymentsJson = callTool("resources_list",
                "{\"apiVersion\":\"apps/v1\",\"kind\":\"Deployment\"}");

        List<ClusterSnapshotEntity> rows = new ArrayList<>();
        rows.addAll(parseItems(podsJson));
        rows.addAll(parseItems(deploymentsJson));

        if (rows.isEmpty()) {
            log.warn("Snapshot vacío; se conserva el anterior");
            return;
        }

        OffsetDateTime capturedAt = OffsetDateTime.now();
        QuarkusTransaction.requiringNew().run(() -> {
            repository.deleteAll();
            for (ClusterSnapshotEntity row : rows) {
                row.capturedAt = capturedAt;
                repository.persist(row);
            }
        });
        responseCache.purgeExpired();
        log.info("Snapshot refrescado desde MCP: {} filas", rows.size());
    }

    private String callTool(String name, String arguments) {
        ToolExecutionRequest request = ToolExecutionRequest.builder()
                .name(name)
                .arguments(arguments)
                .build();
        return readClient.executeTool(request).resultText();
    }

    private List<ClusterSnapshotEntity> parseItems(String json) {
        List<ClusterSnapshotEntity> rows = new ArrayList<>();
        if (json == null || json.isBlank()) {
            return rows;
        }
        try {
            JsonNode items = objectMapper.readTree(json).path("items");
            for (JsonNode item : items) {
                String namespace = text(item, "Namespace");
                String name = text(item, "Name");
                String kind = text(item, "kind");
                if (namespace.isBlank() || name.isBlank() || kind.isBlank()) {
                    continue;
                }
                if (!namespaces.contains("*") && !namespaces.contains(namespace)) {
                    continue;
                }

                ClusterSnapshotEntity entity = new ClusterSnapshotEntity();
                entity.namespace = namespace;
                entity.name = name;
                entity.kind = kind;
                entity.ready = text(item, "Ready");

                if ("Pod".equalsIgnoreCase(kind)) {
                    entity.phase = text(item, "Status");
                    entity.restarts = leadingInt(text(item, "Restarts"));
                } else {
                    int available = item.path("Available").asInt(0);
                    int upToDate = item.path("Up-to-date").asInt(0);
                    entity.phase = available > 0 ? "Available" : "NotAvailable";
                    entity.restarts = 0;
                    entity.message = "up-to-date=" + upToDate + ", available=" + available;
                }
                rows.add(entity);
            }
        } catch (Exception e) {
            log.warn("No se pudo parsear el resultado MCP: {}", e.toString());
        }
        return rows;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? "" : value.asText("");
    }

    private static int leadingInt(String value) {
        Matcher matcher = LEADING_INT.matcher(value == null ? "" : value.trim());
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : 0;
    }
}
