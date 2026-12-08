-- Memoria de conversacion persistente por (usuario + conversationId).
CREATE TABLE IF NOT EXISTS chat_memory_messages (
    id           BIGSERIAL PRIMARY KEY,
    memory_id    VARCHAR(128) NOT NULL,
    message_type VARCHAR(32)  NOT NULL,
    content      TEXT         NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_chat_memory_memory_id
    ON chat_memory_messages (memory_id, id);
