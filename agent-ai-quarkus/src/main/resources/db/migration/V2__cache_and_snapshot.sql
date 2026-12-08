-- Cache de respuestas del agente (evita llamar al LLM en preguntas repetidas).
CREATE TABLE IF NOT EXISTS agent_response_cache (
    answer_hash VARCHAR(64) PRIMARY KEY,
    memory_id   VARCHAR(128) NOT NULL,
    question    TEXT NOT NULL,
    answer      TEXT NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_agent_response_cache_created
    ON agent_response_cache (created_at);

-- Read-model del clúster: lo alimenta el poller (MCP) y lo consulta el agente.
CREATE TABLE IF NOT EXISTS cluster_snapshot (
    id          BIGSERIAL PRIMARY KEY,
    namespace   VARCHAR(128) NOT NULL,
    kind        VARCHAR(64)  NOT NULL,
    name        VARCHAR(253) NOT NULL,
    phase       VARCHAR(64)  NOT NULL,
    ready       VARCHAR(32)  NOT NULL,
    restarts    INT          NOT NULL DEFAULT 0,
    message     TEXT,
    captured_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_cluster_snapshot_namespace
    ON cluster_snapshot (namespace, kind);
