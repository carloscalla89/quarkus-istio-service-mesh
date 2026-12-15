# Diagrama de componentes (módulo Quarkus)

Detalle interno de `agent-ai-quarkus`: recursos REST, casos de uso, guardrails,
agentes `@AiService`, memoria persistente, RAG, caché de respuestas, snapshot del
clúster y medición de tokens.

## Diagrama

```mermaid
flowchart LR
    Dev["Postman / front-ui (Cloud Run o infra-gateway)"] -->|"traceparent + JWT"| EDGE["Borde / Gateway + sidecar Istio<br/>JWT · roles por path<br/>401/403 JSON"]

    EDGE -->|"x-jwt-payload"| TF["RequestResponseLoggingFilter"]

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
        MIP["MeshIdentityParser<br/>decodifica x-jwt-payload"]
        MAP["Exception mappers<br/>400/401/403/422/500"]
    end

    PG["Neon PostgreSQL<br/>memoria · RAG · caché · snapshot"]
    VEC["kb_embeddings (pgvector)"]
    RM["k8s-mcp-read"]
    WM["k8s-mcp-write"]
    MCPGW["mcp-gateway<br/>Envoy · JWT + roles<br/>mTLS al pod destino"]
    KC["Keycloak"]

    TF --> MAP
    TF --> MIP
    MIP -.->|"identidad"| MID
    EDGE -.->|"JWKS"| KC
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
    RA --> MCPGW
    WA --> MCPGW
    MCPGW --> RM
    MCPGW --> WM
    KA --> VEC
    RA -.-> VEC
    RA --> ST
    ST --> SR
    SP --> MCPGW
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

1. El **gateway/sidecar de Istio** valida firma, `iss` y rol por path; sin token o
   sin permiso → `401/403` JSON de Envoy (mismo contrato que `ErrorResponseDto`,
   mensaje genérico) y la petición **no** llega a la app.
2. `RequestResponseLoggingFilter` exige `traceparent` (sin él → `400`) y lee
   `x-jwt-payload` con `MeshIdentityParser` (identidad ya verificada por la malla;
   la app no valida firmas). Sin identidad y con
   `app.security.require-mesh-identity=true` → `401`.
3. El recurso invoca el caso de uso: `RequestGuard` (entrada) → **422** si falla.
4. **Cache**: `sha256(memoryId + pregunta)`; si hay hit vigente → respuesta de la BD
   con `cache=HIT` y `tokens=0` (no se llama al LLM).
5. `MemoryIdResolver` compone `memoryId = usuario:conversación`; el `@AiService` usa
   `PostgresChatMemoryProvider` (memoria en Neon) y, según el caso, el
   `mcp-gateway` (que revalida el JWT y el rol y enruta a `/mcp/read` o `/mcp/write`),
   el snapshot local y/o el retriever RAG (pgvector).
6. `TokenUsageListener` suma los tokens de todos los round-trips; la respuesta
   incluye `data.tokens`.
7. `SecretRedactionGuardrail` (salida) redacta secretos antes de responder.
8. En `operate`: se invalida `agent_response_cache` y se refresca el snapshot.

> En **dev** (`quarkus:dev`) no hay sidecar: `application-dev.properties` pone
> `app.security.require-mesh-identity=false` y la identidad cae a `anonymous`.


## Componentes clave

| Componente | Responsabilidad |
|---|---|
| `RequestGuard` | guardrails de entrada sobre el mensaje crudo (antes de RAG) |
| `SecretRedactionGuardrail` | guardrail de salida: redacta JWT/claves/contraseñas |
| `PostgresChatMemoryProvider` + `PanacheChatMemoryStore` | memoria por `memoryId` con transacción propia |
| `AgentResponseCache` + `AgentResponseCacheRepository` | cache de respuestas con TTL e invalidación |
| `ClusterSnapshotPoller` | alimenta `cluster_snapshot` desde MCP cada 15s |
| `ClusterSnapshotTools` | tool local `clusterSnapshot()` que lee el snapshot (BD) |
| `MeshIdentityParser` + `RequestContext` | identidad y contexto (trace, token) por request; **no** verifica firmas |
| `TokenUsageRecorder` + `TokenUsageListener` | acumula y expone los tokens por petición |
| `KnowledgeAgent` + `/knowledge` | RAG vertical con pgvector + ingesta propia |
| `GuardrailViolationInputMapper` | 422 con `ErrorResponseDto` |
