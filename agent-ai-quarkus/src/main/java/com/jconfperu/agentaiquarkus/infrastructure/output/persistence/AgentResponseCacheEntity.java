package com.jconfperu.agentaiquarkus.infrastructure.output.persistence;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

/**
 * Respuesta cacheada del agente. La clave es el hash de
 * (memoryId + pregunta normalizada); se descarta por TTL en la lectura.
 */
@Entity
@Table(name = "agent_response_cache")
public class AgentResponseCacheEntity extends PanacheEntityBase {

    @Id
    @Column(name = "answer_hash", nullable = false, length = 64)
    public String answerHash;

    @Column(name = "memory_id", nullable = false, length = 128)
    public String memoryId;

    @Column(name = "question", nullable = false, columnDefinition = "text")
    public String question;

    @Column(name = "answer", nullable = false, columnDefinition = "text")
    public String answer;

    @Column(name = "created_at", nullable = false)
    public OffsetDateTime createdAt;
}
