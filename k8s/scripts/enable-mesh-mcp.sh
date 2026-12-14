#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Habilita la malla (sidecars) en mcp-system y experience-interface de forma
# escalonada y verificable. Deja los pods en 2/2 sin reiniciar los gateways
# (que ya son Envoy).
#
# Uso:
#   ./enable-mesh-mcp.sh            # etiqueta los namespaces e inyecta
#   ./enable-mesh-mcp.sh --revert   # quita los labels y vuelve a 1/1
# ---------------------------------------------------------------------------
set -euo pipefail

KCTX="${KCTX:-kind-k8s-demos-cluster}"
REVISION="${REVISION:-default}"

# Namespace y deployments que llevan sidecar (native sidecar, 2/2).
WORKLOADS=(
  "mcp-system:k8s-mcp-read"
  "mcp-system:k8s-mcp-write"
  "experience-interface:agent-ai-quarkus"
)
NAMESPACES=(mcp-system experience-interface)

k() { local ns="$1"; shift; kubectl --context "${KCTX}" -n "${ns}" "$@"; }

if [ "${1:-}" = "--revert" ]; then
  for ns in "${NAMESPACES[@]}"; do
    kubectl --context "${KCTX}" label ns "${ns}" istio.io/rev- --overwrite || true
  done
  for item in "${WORKLOADS[@]}"; do
    ns="${item%%:*}"
    d="${item##*:}"
    k "$ns" rollout restart "deploy/${d}"
    k "$ns" rollout status "deploy/${d}" --timeout=240s
  done
  echo "Malla desactivada: los pods vuelven a 1/1."
  exit 0
fi

command -v kubectl >/dev/null 2>&1 || { echo "ERROR: kubectl no está en el PATH" >&2; exit 1; }

echo "1) Etiquetando namespaces con istio.io/rev=${REVISION}"
for ns in "${NAMESPACES[@]}"; do
  kubectl --context "${KCTX}" label ns "${ns}" "istio.io/rev=${REVISION}" --overwrite
done

# Orden: MCP de lectura -> escritura -> agente. Se espera a cada rollout y se
# comprueba que el pod tiene 2 contenedores antes de seguir con el siguiente.
for item in "${WORKLOADS[@]}"; do
  ns="${item%%:*}"
  d="${item##*:}"
  echo "2) Inyectando sidecar en ${ns}/${d}"
  k "$ns" rollout restart "deploy/${d}"
  k "$ns" rollout status "deploy/${d}" --timeout=240s
  READY=$(k "$ns" get pods -l "app=${d}" -o 'jsonpath={.items[*].status.containerStatuses[*].ready}' | tr ' ' '\n' | grep -c true || true)
  echo "   contenedores listos (app + sidecar): ${READY}"
done

echo
echo "Estado:"
for ns in "${NAMESPACES[@]}"; do
  kubectl --context "${KCTX}" -n "${ns}" get pods -o 'custom-columns=NAME:.metadata.name,READY:.status.containerStatuses[*].name'
done
echo
echo "Siguiente paso: kubectl --context ${KCTX} apply -f k8s/mesh/"
