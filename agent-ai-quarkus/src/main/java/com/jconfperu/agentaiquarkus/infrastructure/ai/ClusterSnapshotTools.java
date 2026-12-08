package com.jconfperu.agentaiquarkus.infrastructure.ai;

import com.jconfperu.agentaiquarkus.infrastructure.output.persistence.ClusterSnapshotEntity;
import com.jconfperu.agentaiquarkus.infrastructure.output.persistence.ClusterSnapshotRepository;
import dev.langchain4j.agent.tool.Tool;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;

/**
 * Tool local del agente de lectura que responde estados agregados desde el
 * snapshot de la base de datos (alimentado por MCP). Evita repetir llamadas MCP
 * caras para preguntas de estado/réplicas.
 */
@ApplicationScoped
public class ClusterSnapshotTools {

    private final ClusterSnapshotRepository repository;

    @Inject
    public ClusterSnapshotTools(ClusterSnapshotRepository repository) {
        this.repository = repository;
    }

    @Tool("""
            Devuelve el estado agregado de pods y deployments (namespace, tipo, nombre,
            fase, ready y reinicios) desde el snapshot guardado en la base de datos, que
            se refresca desde el servidor MCP cada pocos segundos.
            Úsalo para preguntas de estado general o de réplicas. Para logs, eventos o el
            detalle de un recurso concreto, usa las herramientas MCP.
            """)
    public String clusterSnapshot() {
        List<ClusterSnapshotEntity> rows = repository.findAllOrdered();
        if (rows.isEmpty()) {
            return "El snapshot del clúster está vacío (aún se está refrescando).";
        }

        StringBuilder out = new StringBuilder("Snapshot del clúster (desde la BD, refrescado por MCP):\n");
        String currentNamespace = "";
        for (ClusterSnapshotEntity row : rows) {
            if (!row.namespace.equals(currentNamespace)) {
                currentNamespace = row.namespace;
                out.append('\n').append('[').append(currentNamespace).append("]\n");
            }
            out.append("- ").append(row.kind).append(' ').append(row.name)
                    .append(" phase=").append(row.phase)
                    .append(" ready=").append(row.ready);
            if (row.restarts > 0) {
                out.append(" restarts=").append(row.restarts);
            }
            if (row.message != null && !row.message.isBlank()) {
                out.append(" (").append(row.message).append(')');
            }
            out.append('\n');
        }
        return out.toString();
    }
}
