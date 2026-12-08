package com.jconfperu.agentaiquarkus.infrastructure.output.persistence;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Repositorio Panache del cache de respuestas del agente. La clave primaria es
 * un {@code String} (hash SHA-256), por eso se usa {@link PanacheRepositoryBase}.
 */
@ApplicationScoped
public class AgentResponseCacheRepository implements PanacheRepositoryBase<AgentResponseCacheEntity, String> {
}
