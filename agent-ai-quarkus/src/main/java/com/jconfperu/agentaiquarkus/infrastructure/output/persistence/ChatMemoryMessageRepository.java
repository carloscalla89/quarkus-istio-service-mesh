package com.jconfperu.agentaiquarkus.infrastructure.output.persistence;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

/**
 * Repositorio Panache para los mensajes de memoria de conversación.
 */
@ApplicationScoped
public class ChatMemoryMessageRepository implements PanacheRepository<ChatMemoryMessageEntity> {

    /**
     * Devuelve los mensajes de una memoria en orden cronológico.
     *
     * @param memoryId identificador de la memoria (usuario:conversación)
     * @return los mensajes persistidos, del más antiguo al más reciente
     */
    public List<ChatMemoryMessageEntity> findByMemoryId(String memoryId) {
        return find("memoryId = ?1 order by id", memoryId).list();
    }
}
