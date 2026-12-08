package com.jconfperu.agentaiquarkus.infrastructure.output.persistence;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

/**
 * Repositorio Panache del snapshot del clúster.
 */
@ApplicationScoped
public class ClusterSnapshotRepository implements PanacheRepository<ClusterSnapshotEntity> {

    /**
     * Devuelve el snapshot de un namespace ordenado por tipo y nombre.
     *
     * @param namespace namespace a consultar
     * @return filas del snapshot
     */
    public List<ClusterSnapshotEntity> findByNamespace(String namespace) {
        return find("namespace = ?1 order by kind, name", namespace).list();
    }

    /**
     * Devuelve el snapshot completo ordenado por namespace, tipo y nombre.
     *
     * @return todas las filas del snapshot
     */
    public List<ClusterSnapshotEntity> findAllOrdered() {
        return find("order by namespace, kind, name").list();
    }
}
