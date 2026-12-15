import { useState } from 'react'
import { queryAgent } from '../api/agent'
import type { AgentResult, TokenUsage } from '../types'
import { formatTokens } from '../utils'

const PODS = ['app-healthy', 'app-crashloop', 'app-image-error', 'app-oom', 'app-pending']

// OOMKilled e ImagePullBackOff van primero: si una línea menciona varios estados,
// el más específico (el motivo real) gana sobre "CrashLoopBackOff".
const STATUS_ORDER = [
  'OOMKilled',
  'ImagePullBackOff',
  'ErrImagePull',
  'CrashLoopBackOff',
  'Pending',
  'Running',
  'Completed',
  'Error',
]

const QUESTION =
  'Lista los pods con la etiqueta demo=jconf26 en el namespace apps, uno por línea, ' +
  'con su nombre, su estado actual (Running, Pending, CrashLoopBackOff, ImagePullBackOff u OOMKilled) ' +
  'y el motivo del error si lo tiene. No resumas: muestra la lista.'

function dotClass(status: string): string {
  const value = status.toLowerCase()
  if (value.includes('running')) return 'running'
  if (value.includes('pending')) return 'pending'
  if (value.includes('pull')) return 'pull'
  if (value.includes('oom')) return 'oom'
  if (value.includes('crash') || value.includes('error')) return 'crash'
  return 'unknown'
}

function parseAnswer(answer: string): Record<string, string> {
  const parsed: Record<string, string> = {}
  for (const line of answer.split('\n')) {
    for (const pod of PODS) {
      if (!parsed[pod] && line.includes(pod)) {
        const status = STATUS_ORDER.find(candidate => line.includes(candidate))
        if (status) parsed[pod] = status
      }
    }
  }
  return parsed
}

export default function ClusterStatus({
  token,
  onUsage,
}: {
  token: string
  onUsage?: (usage: TokenUsage) => void
}) {
  const [statuses, setStatuses] = useState<Record<string, string> | null>(null)
  const [raw, setRaw] = useState('')
  const [result, setResult] = useState<AgentResult | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  async function refresh() {
    setLoading(true)
    setError('')
    const response = await queryAgent(token, QUESTION, 'status')
    setResult(response)
    if (response.ok && response.data) {
      setRaw(response.data.answer)
      setStatuses(parseAnswer(response.data.answer))
      if (response.data.tokens) onUsage?.(response.data.tokens)
    } else {
      setError(`[${response.error?.status}] ${response.error?.message}`)
    }
    setLoading(false)
  }

  const parsed = statuses ?? {}

  return (
    <section className="panel stack">
      <h2>Estado del clúster (MCP → snapshot en BD)</h2>
      <div className="row">
        <button className="primary" onClick={refresh} disabled={loading}>
          {loading ? 'Consultando…' : 'Refrescar estado'}
        </button>
        {statuses && <span className="hint">pods demo=jconf26 · namespace apps</span>}
        {result?.data?.cache === 'HIT' && (
          <span className="cache-hit">CACHE HIT · 0 tokens</span>
        )}
        {result?.data?.tokens && result.data.cache !== 'HIT' && (
          <span className="tokens">
            ↑{formatTokens(result.data.tokens.input)} ↓{formatTokens(result.data.tokens.output)}
          </span>
        )}
      </div>

      {error && <div className="error-box">{error}</div>}

      {statuses && (
        <>
          <div className="status-grid">
            {PODS.map(pod => {
              const status = parsed[pod] ?? 'desconocido'
              return (
                <div className="status-card" key={pod}>
                  <span className={`dot ${dotClass(parsed[pod] ?? '')}`} />
                  <span className="pod">{pod}</span>
                  <span className="st">{status}</span>
                </div>
              )
            })}
          </div>
          <details>
            <summary>Ver respuesta completa del agente</summary>
            <pre className="raw">{raw}</pre>
          </details>
        </>
      )}

      {!statuses && !loading && (
        <div className="hint">
          Pulsa “Refrescar estado” para que el agente responda desde el snapshot (BD) o MCP y pinte los estados.
        </div>
      )}
    </section>
  )
}
