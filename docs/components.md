# Diagrama de componentes (módulo Quarkus)

Detalle interno de `agent-ai-quarkus` con sus capas Clean Architecture y el flujo
de una petición desde el recurso REST hasta los servidores MCP.

## Diagrama

```mermaid
flowchart LR
    Dev["Postman"] -->|"traceparent + JWT"| TF["RequestResponseLoggingFilter"]

    subgraph rest["infrastructure/input/rest"]
        QR["AgentQueryResource<br/>@RolesAllowed developer, operator, sre"]
        OR["AgentOperateResource<br/>@RolesAllowed operator, sre"]
    end

    subgraph sec["Seguridad"]
        JWT["SmallRye JWT<br/>(valida Authorization)"]
        MAP["Exception mappers<br/>ErrorResponseDto (400/401/403/500)"]
    end

    subgraph app["application"]
        QU["QueryAgentUseCase"]
        OU["OperateAgentUseCase<br/>(exige confirm:true)"]
    end

    subgraph ai["infrastructure/ai"]
        RA["ReadAgent<br/>(@AiService)"]
        WA["WriteAgent<br/>(@AiService)"]
    end

    D["domain<br/>model · service(ports) · dto"]

    RM["k8s-mcp-read<br/>(MCP read_only)"]
    WM["k8s-mcp-write<br/>(MCP no-destructive)"]
    KC["Keycloak<br/>(realm jconf)"]

    TF -->|"1. sin traceparent → 400"| MAP
    TF -->|"2. 401/403 según rol"| JWT
    JWT -.->|"3. JWKS"| KC
    QR --> QU --> RA -->|"@McpToolBox k8s-read"| RM
    OR --> OU --> WA -->|"@McpToolBox k8s-write"| WM
    QU -.-> D
    OU -.-> D
```

## Flujo numerado

1. El filtro `RequestResponseLoggingFilter` exige `traceparent` válido; sin él, `400`.
2. SmallRye JWT valida el `Authorization: Bearer` contra el JWKS de Keycloak; token
   inválido → `401`, rol insuficiente → `403` (mappers con `ErrorResponseDto`).
3. El recurso autorizado invoca el caso de uso, que traduce el DTO al dominio y (en
   `/operate`) valida `confirm: true` antes de actuar.
4. El caso de uso llama al puerto (`ReadAgentPort` / `WriteAgentPort`), implementado
   por el `@AiService` correspondiente.
5. El `@AiService` invoca solo las tools del MCP server indicado en `@McpToolBox`.

## Componentes clave

| Componente | Responsabilidad |
|---|---|
| `RequestResponseLoggingFilter` | traceparent + MDC (`trace_id`/`span_id`/`parent_id`) |
| `AgentQueryResource` / `AgentOperateResource` | transporte del DTO y status desde `statusCode` |
| `QueryAgentUseCase` / `OperateAgentUseCase` | orquestación y auditoría |
| `ReadAgent` / `WriteAgent` | `@AiService` de LangChain4j (`@SystemMessage`, `@McpToolBox`) |
| `GenericResponseDto` / `ErrorResponseDto` | contratos genéricos de respuesta/error |
