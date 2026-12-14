import { useState } from 'react'
import { operateAgent, newConversationId } from '../api/agent'
import type { AgentResult, Session, TokenUsage } from '../types'
import { formatTokens } from '../utils'

const DEFAULT_ACTION = 'Escala el deployment demo-scale del namespace default a 2 réplicas.'

export default function OperatePanel({
  session,
  onUsage,
}: {
  session: Session
  onUsage?: (usage: TokenUsage) => void
}) {
  const canWrite = session.roles.includes('operator') || session.roles.includes('sre')
  const [message, setMessage] = useState(DEFAULT_ACTION)
  const [confirm, setConfirm] = useState(false)
  const [conversationId] = useState(() => newConversationId())
  const [loading, setLoading] = useState(false)
  const [result, setResult] = useState<AgentResult | null>(null)

  async function run() {
    setLoading(true)
    const response = await operateAgent(session.token, message, confirm, conversationId)
    setResult(response)
    if (response.ok && response.data?.tokens) onUsage?.(response.data.tokens)
    setLoading(false)
  }

  const tokens = result?.data?.tokens

  return (
    <section className={`panel stack ${canWrite ? '' : 'dim'}`}>
      <h2>Agente de escritura · POST /operate</h2>
      <p className="hint">
        Disponible solo para roles <b>operator</b> y <b>sre</b>. La operación exige
        confirmación explícita y no incluye acciones destructivas.
      </p>
      <textarea
        value={message}
        onChange={event => setMessage(event.target.value)}
        disabled={!canWrite}
      />
      <label className="row">
        <input
          type="checkbox"
          checked={confirm}
          onChange={event => setConfirm(event.target.checked)}
          disabled={!canWrite}
        />
        <span className="hint">
          Confirmo que quiero ejecutar esta acción real en el clúster (confirm: true)
        </span>
      </label>
      <div className="row">
        <button
          className="danger"
          onClick={run}
          disabled={!canWrite || loading || !confirm || !message.trim()}
        >
          {loading ? 'Ejecutando…' : 'Ejecutar'}
        </button>
        <span className="hint">MCP → k8s-mcp-write (sin delete/exec)</span>
      </div>

      {result && result.ok && tokens && (
        <div className="token-badge miss">
          <span className="badge-metric">
            <span className="badge-label">entrada</span>
            <span>{formatTokens(tokens.input)}</span>
          </span>
          <span className="badge-metric">
            <span className="badge-label">salida</span>
            <span>{formatTokens(tokens.output)}</span>
          </span>
          <span className="badge-metric">
            <span className="badge-label">total</span>
            <span className="badge-total">{formatTokens(tokens.total)}</span>
          </span>
        </div>
      )}

      {result &&
        (result.ok ? (
          <div className="ok-box answer">{result.data?.answer}</div>
        ) : (
          <div className="error-box">
            [{result.error?.status}] {result.error?.message}
          </div>
        ))}

      {result && (
        <div className="meta">
          trace_id <span className="trace">{result.traceId}</span>
        </div>
      )}
    </section>
  )
}
