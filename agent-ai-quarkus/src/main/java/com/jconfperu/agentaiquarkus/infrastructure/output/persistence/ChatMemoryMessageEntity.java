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
 * Mensaje persistido de una conversación. El {@code memoryId} incluye el usuario
 * del JWT y el {@code conversationId}, de modo que las memorias quedan aisladas
 * por rol/usuario y por conversación.
 */
@Entity
@Table(name = "chat_memory_messages")
public class ChatMemoryMessageEntity extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "memory_id", nullable = false, length = 128)
    public String memoryId;

    @Column(name = "message_type", nullable = false, length = 32)
    public String messageType;

    @Column(name = "content", nullable = false, columnDefinition = "text")
    public String content;

    @Column(name = "created_at", nullable = false)
    public OffsetDateTime createdAt;
}
