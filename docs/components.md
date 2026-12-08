# Diagrama de componentes (módulo Quarkus)

Detalle interno de `agent-ai-quarkus`: recursos REST, casos de uso, guardrails,
agentes `@AiService`, memoria persistente, RAG, caché de respuestas, snapshot del
clúster y medición de tokens.

## Diagrama

```mermaid
flowchart LR
    Dev["Postman / agent-ui (vía Gateway)"] -->|"traceparent + JWT"| TF["RequestResponseLoggingFilter"]

    subgraph rest["infrastructure/input/rest"]
        QR["AgentQueryResource<br/>/query"]
        OR["AgentOperateResource<br/>/operate"]
        KR["AgentKnowledgeResource<br/>/knowledge"]
    end

    subgraph app["application"]
        RG["RequestGuard<br/>(guardrails de entrada)"]
        QU["QueryAgentUseCase<br/>cache HIT/MISS"]
        OU["OperateAgentUseCase<br/>invalida cache"]
        KU["KnowledgeUseCase"]
        MID["MemoryIdResolver"]
        TUR["TokenUsageRecorder"]
    end

    subgraph ai["infrastructure/ai"]
        RA["ReadAgent (@AiService)"]
        WA["WriteAgent (@AiService)"]
        KA["KnowledgeAgent (@AiService)"]
        MP["PostgresChatMemoryProvider"]
        OG["SecretRedactionGuardrail"]
        ST["ClusterSnapshotTools<br/>(tool local)"]
        TL["TokenUsageListener"]
    end

    subgraph pers["infrastructure/output/persistence"]
        CS["PanacheChatMemoryStore"]
        CR["ChatMemoryMessageRepository"]
        RC["AgentResponseCache"]
        SP["ClusterSnapshotPoller<br/>@Scheduled 15s"]
        SR["ClusterSnapshotRepository"]
    end

    subgraph sec["Seguridad"]
        JWT["SmallRye JWT"]
        MAP["Exception mappers<br/>400/401/403/422/500"]
    end

    PG["Neon PostgreSQL<br/>memoria · RAG · caché · snapshot"]
    VEC["kb_embeddings (pgvector)"]
    RM["k8s-mcp-read"]
    WM["k8s-mcp-write"]
    KC["Keycloak"]

    TF --> MAP
    TF --> JWT
    JWT -.-> KC
    QR --> QU
    OR --> OU
    KR --> KU
    QU --> RG
    OU --> RG
    KU --> RG
    QU --> MID
    OU --> MID
    KU --> MID
    QU --> RA
    OU --> WA
    KU --> KA
    QU --> RC
    KU --> RC
    OU --> RC
    OU --> SP
    RA --> RM
    WA --> WM
    KA --> VEC
    RA -.-> VEC
    RA --> ST
    ST --> SR
    SP --> RM
    SP --> SR
    RA --> MP
    WA --> MP
    KA --> MP
    MP --> CS
    CS --> CR
    CR --> PG
    RC --> PG
    SR --> PG
    QU --> TUR
    KU --> TUR
    OU --> TUR
    TL --> TUR
    RA -.-> TL
    WA -.-> TL
    KA -.-> TL
    RA -.-> OG
    WA -.-> OG
    KA -.-> OG
```

## Flujo de una petición

1. `RequestResponseLoggingFilter` exige `traceparent`; sin él → `400`.
2. SmallRye JWT valida el `Authorization: Bearer` (401/403 vía mappers).
3. El recurso invoca el caso de uso: `RequestGuard` (entrada) → **422** si falla.
4. **Cache**: `sha256(memoryId + pregunta)`; si hay hit vigente → respuesta de la BD
   con `cache=HIT` y `tokens=0` (no se llama al LLM).
5. `MemoryIdResolver` compone `memoryId = usuario:conversación`; el `@AiService` usa
   `PostgresChatMemoryProvider` (memoria en Neon) y, según el caso, MCP read/write,
   el snapshot local y/o el retriever RAG (pgvector).
6. `TokenUsageListener` suma los tokens de todos los round-trips; la respuesta
   incluye `data.tokens`.
7. `SecretRedactionGuardrail` (salida) redacta secretos antes de responder.
8. En `operate`: se invalida `agent_response_cache` y se refresca el snapshot.

## Componentes clave

| Componente | Responsabilidad |
|---|---|
| `RequestGuard` | guardrails de entrada sobre el mensaje crudo (antes de RAG) |
| `SecretRedactionGuardrail` | guardrail de salida: redacta JWT/claves/contraseñas |
| `PostgresChatMemoryProvider` + `PanacheChatMemoryStore` | memoria por `memoryId` con transacción propia |
| `AgentResponseCache` + `AgentResponseCacheRepository` | cache de respuestas con TTL e invalidación |
| `ClusterSnapshotPoller` | alimenta `cluster_snapshot` desde MCP cada 15s |
| `ClusterSnapshotTools` | tool local `clusterSnapshot()` que lee el snapshot (BD) |
| `TokenUsageRecorder` + `TokenUsageListener` | acumula y expone los tokens por petición |
| `KnowledgeAgent` + `/knowledge` | RAG vertical con pgvector + ingesta propia |
| `GuardrailViolationInputMapper` | 422 con `ErrorResponseDto` |
