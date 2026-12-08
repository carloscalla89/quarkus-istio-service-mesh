package com.jconfperu.agentaiquarkus.infrastructure.output.persistence;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

/**
 * Fila del read-model del clúster (pods y deployments). La refresca el
 * {@code ClusterSnapshotPoller} usando los clientes MCP y la lee la tool
 * {@code clusterSnapshot} del agente de lectura.
 */
@Entity
@Table(name = "cluster_snapshot")
public class ClusterSnapshotEntity extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "namespace", nullable = false, length = 128)
    public String namespace;

    @Column(name = "kind", nullable = false, length = 64)
    public String kind;

    @Column(name = "name", nullable = false, length = 253)
    public String name;

    @Column(name = "phase", nullable = false, length = 64)
    public String phase;

    @Column(name = "ready", nullable = false, length = 32)
    public String ready;

    @Column(name = "restarts", nullable = false)
    public int restarts;

    @Column(name = "message", columnDefinition = "text")
    public String message;

    @Column(name = "captured_at", nullable = false)
    public OffsetDateTime capturedAt;
}
