# mesh — authN/authZ en el pod + mTLS estricta

Segunda capa de defensa de los dos planos. Los gateways siguen validando en el
borde; aquí la validación ocurre **en el sidecar del pod destino**:

```
                        ┌─ experience-interface ─────────────────────────┐
:9090 (front-ui dev / Postman) ──► infra-gateway (Envoy) ──mTLS──► agente [2/2]
                        │                              jwt_authn + rbac  │
                        │    agente ──HTTP+JWT──► mcp-gateway (Envoy)    │
                        └───────────────────────────────────────────────┘
                                  │
                                  ├──mTLS + principal──► k8s-mcp-read  [2/2]
                                  └──mTLS + principal──► k8s-mcp-write [2/2]
                                        (namespace mcp-system)

mTLS global: PeerAuthentication STRICT en istio-system (todo workload con
sidecar rechaza tráfico HTTP plano de otro pod). Excepción: Keycloak, fuera de
la malla (JWKS y token endpoint en texto plano dentro del clúster).
```

## Estructura

| Ruta | Namespace | Efecto |
|---|---|---|
| `meshwide/peerauthentication-mtls-strict.yaml` | `istio-system` | `STRICT` para **toda** la malla: sin mTLS no se entra |
| `agent/requestauthentication-agent.yaml` | `experience-interface` | el sidecar del agente valida el JWT y publica el payload en `x-jwt-payload` |
| `agent/authorizationpolicy-agent.yaml` | `experience-interface` | solo el principal `sa/infra-gateway-istio` (ns `istio-ingress-infra`) + rol por path (sustituye a los `@RolesAllowed`) |
| `agent/envoyfilter-json-errors-agent.yaml` | `experience-interface` | 401/403 como JSON con forma de `ErrorResponseDto` |
| `agent/telemetry-agent-accesslog.yaml` | `experience-interface` | access log del sidecar: prueba de quién rechazó la petición |
| `mcp-gateway/requestauthentication-keycloak.yaml` | `mcp-system` | el gateway valida firma e `iss` del realm `jconf` |
| `mcp-gateway/authorizationpolicy-mcp.yaml` | `mcp-system` | roles por path en el borde (`/mcp/read*`, `/mcp/write*`) |
| `mcp-gateway/envoyfilter-json-errors-mcp-gateway.yaml` | `mcp-system` | 401/403 JSON en el gateway |
| `mcp-servers/requestauthentication-mcp-*.yaml` | `mcp-system` | el sidecar del MCP revalida firma e `iss` |
| `mcp-servers/authorizationpolicy-mcp-*.yaml` | `mcp-system` | solo el principal `sa/mcp-gateway-istio` **y** rol del realm |
| `mcp-servers/destinationrule-mcp-*.yaml` | `mcp-system` | `ISTIO_MUTUAL` explícito + sin recorte de conexiones (SSE) |

Las NetworkPolicy viven en `k8s/networkpolicy/` (son de red/CNI, no de Istio):
default-deny en `mcp-system` y `experience-interface` + allowlist explícita
(gateway → MCP, agente → gateway, infra-gateway → agente). El borde
`infra-gateway` vive en el namespace `istio-ingress-infra` (`k8s/infra-gateway/`) y
su principal mTLS es `cluster.local/ns/istio-ingress-infra/sa/infra-gateway-istio`.

## Aplicar

```bash
C="--context kind-k8s-demos-cluster"

# 1) inyección escalonada (mcp-system y experience-interface; deja los pods en 2/2)
k8s/scripts/enable-mesh-mcp.sh

# 2) políticas de malla (recursivo: hay subcarpetas)
kubectl $C apply -R -f k8s/mesh/
```

Los pods del MCP y el agente usan **native sidecar** (initContainer con
`restartPolicy: Always`), soportado por Kubernetes 1.36: por eso `get pods` marca
`2/2` aunque el contenedor extra no esté en `.spec.containers`.

## Verificación

| Prueba | Esperado |
|---|---|
| `developer` → `:9091/mcp/read` | `200` |
| `operator` → `:9091/mcp/write` | `200` |
| `developer` → `:9091/mcp/write` | `403` (gateway) |
| sin token / token inválido en el gateway | `403` / `401` |
| curl **texto plano** desde un pod sin mesh al MCP (con la NetworkPolicy abierta) | `curl: (56) Connection reset by peer` (STRICT global) |
| llamada directa al MCP desde el agente (netpol abierta, JWT válido) | `403` del sidecar destino (principal ≠ gateway) |
| agente → `k8s-mcp-read:9001` sin abrir netpol | `000` (NetworkPolicy default-deny) |
| pod de `mcp-system` → agente `:8080` | `000` (NetworkPolicy default-deny) |
| token inválido al agente (`:9090`) | `401` de Envoy (JSON) y **sin** `[START] - REQUEST` en la app |
| sin token al agente (`:9090`) | `403` de Envoy (JSON) |
| `developer` → `/operate` | `403` JSON del sidecar (mensaje genérico) |
| `/query` y `/operate` del agente | `200`, `agent=read` / `agent=write` |
| probes de los pods (agente + 2 MCP; `infra-gateway-istio` es 1/1 sin sidecar) | `2/2` / `1/1` ready, sin reinicios |

Cómo reproducir la demo de las tres capas (abriendo la red solo un momento):

```bash
# permitir temporalmente al agente y al namespace default llegar al MCP
kubectl -n mcp-system apply -f - <<'EOF'
apiVersion: networking.k8s.io/v1
kind: NetworkPolicy
metadata: {name: tmp-verify-mcp-read, namespace: mcp-system}
spec:
  podSelector: {matchLabels: {app: k8s-mcp-read}}
  policyTypes: [Ingress]
  ingress:
    - from:
        - namespaceSelector: {matchLabels: {kubernetes.io/metadata.name: experience-interface}}
          podSelector: {matchLabels: {app: agent-ai-quarkus}}
        - namespaceSelector: {matchLabels: {kubernetes.io/metadata.name: default}}
      ports: [{protocol: TCP, port: 9001}]
EOF

# 1) identidad: el agente (SA del namespace experience-interface) recibe 403 del RBAC del sidecar
kubectl -n experience-interface exec deploy/agent-ai-quarkus -c istio-proxy -- \
  curl -s -o /dev/null -w '%{http_code}\n' -X POST http://k8s-mcp-read.mcp-system.svc.cluster.local:9001/mcp \
  -H 'Content-Type: application/json' -H "Authorization: Bearer $TOKEN" -d '{}'

# 2) STRICT: desde un pod sin mesh -> connection reset
kubectl -n default run plain-probe --restart=Never --image=curlimages/curl -- \
  curl -sS -m 6 http://k8s-mcp-read.mcp-system.svc.cluster.local:9001/healthz

kubectl -n mcp-system delete networkpolicy tmp-verify-mcp-read
kubectl -n default delete pod plain-probe
```

## Revertir

```bash
k8s/scripts/enable-mesh-mcp.sh --revert            # pods vuelven a 1/1
kubectl --context kind-k8s-demos-cluster delete -R -f k8s/mesh/
```

## PoC: la app ya no valida el JWT

El microservicio `agent-ai-quarkus` **no verifica la firma**. La cadena es:

1. El sidecar del agente ejecuta `jwt_authn` con el JWKS de Keycloak (firma + `iss`).
2. Con `outputPayloadToHeader: x-jwt-payload` deja el payload ya verificado en un header.
3. `MeshIdentityParser` lo decodifica (base64url → JSON, **sin criptografía**) y el
   filtro lo publica en `RequestContext`.
4. `MemoryIdResolver` compone `memoryId = <usuario>:<conversación>` con esa identidad.

En la app se quitó `@RolesAllowed` y se deshabilitó SmallRye JWT
(`quarkus.smallrye-jwt.enabled=false`); los permisos por rol los exige la
`AuthorizationPolicy` del pod.

**Cómo se demuestra en vivo** (sin el paso de borrar/restaurar la política):

| Observación | Significado |
|---|---|
| `401` con cuerpo JSON genérico (`{"status":401,"error":"Unauthorized","message":"Authentication is required..."}`) | respondió Envoy, no la app (la app usaría "Missing authenticated identity...") |
| Ese `traceparent` **no** aparece como `[START] - REQUEST` en `-c agent-ai-quarkus` | la app no procesó la petición |
| El mismo request sí aparece en `-c istio-proxy` (access log) | la decisión fue de la malla |
| Quitar el header `x-jwt-payload` de una petición que llegue al filtro → `401` de la app | red de seguridad sin criptografía |

> **El port-forward no sirve para esta PoC**: `kubectl port-forward` conecta por
> **loopback dentro del pod**, y el sidecar no intercepta loopback. La petición
> llega a la app sin `x-jwt-payload` → `401`. El camino válido es el
> `infra-gateway` (`:9090/jconfperu/...`).

## Límites conocidos

- **La app depende al 100 % de la malla**: sin sidecar (o con `--revert`) no hay
  autorización por rol; solo queda el chequeo de presencia del header (`401`). Es
  el precio de mover authN/authZ a infraestructura.
- **En `dev`** (`application-dev.properties`) el chequeo de identidad está
  desactivado (`app.security.require-mesh-identity=false`) porque no hay sidecar:
  la identidad cae a `anonymous`.
- **Sigue sin haber allowlist por tool**: Envoy no inspecciona el JSON-RPC. El
  filtrado lo hacen `read_only`/`disabled_tools` y el RBAC del clúster.
- **Los 401/403 JSON son `EnvoyFilter`**: config cruda de Envoy (`v1alpha3`). Tras
  un upgrade de Istio, verificar los tres `envoyfilter-json-errors-*` con
  `istioctl proxy-config listener <pod> -o json | jq '.[].local_reply_config'`.
  El cuerpo es estático (timestamp, status, error, message, path, `errors: []`);
  nace de `local_reply_config`, así que solo reformatea lo que Envoy genera
  localmente y nunca la respuesta de la app.
- **Los gateways no llevan sidecar**: el `PeerAuthentication` global no les aplica
  (su listener es el que declara el `Gateway`). El tramo agente → mcp-gateway es
  HTTP + JWT (el gateway es el borde de confianza del plano MCP); el tramo
  gateway → MCP servers sí es mTLS STRICT.
- **Keycloak no está en la malla** (`keycloak` sin label): el sidecar le pide el
  JWKS en texto plano dentro del clúster. Es la excepción documentada al "todo
  mTLS"; en la nube, TLS.
- **Gateways de larga vida**: tras inyectar sidecars, un `mcp-gateway` o
  `infra-gateway` con días de antigüedad puede fallar con `503 upstream connect
  error ... reset reason: connection termination` (certificados/config viejos).
  Se arregla con `kubectl rollout restart deploy/<gateway>-istio`.
- **`istioctl` local 1.22 vs control plane 1.31**: `proxy-config` funciona;
  `istioctl analyze` puede avisar del skew.
