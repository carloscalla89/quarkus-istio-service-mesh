package com.jconfperu.agentaiquarkus.domain.service;

/**
 * Puerto para refrescar el read-model del clúster (snapshot alimentado por MCP).
 */
public interface ClusterSnapshotPort {

    /**
     * Refresca el snapshot de forma inmediata.
     */
    void refreshNow();
}
