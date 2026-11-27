import { useState } from 'react'
import { operateAgent } from '../api/agent'
import type { AgentResult, Session } from '../types'

const DEFAULT_ACTION = 'Escala el deployment demo-scale del namespace default a 2 réplicas.'

export default function OperatePanel({ session }: { session: Session }) {
  const canWrite = session.roles.includes('operator') || session.roles.includes('sre')
  const [message, setMessage] = useState(DEFAULT_ACTION)
  const [confirm, setConfirm] = useState(false)
  const [loading, setLoading] = useState(false)
  const [result, setResult] = useState<AgentResult | null>(null)

  async function run() {
    setLoading(true)
    setResult(await operateAgent(session.token, message, confirm))
    setLoading(false)
  }

  return (
    <section className={`panel stack ${canWrite ? '' : 'dim'}`}>
      <h2>Agente de escritura · POST /operate</h2>
      {!canWrite && (
        <div className="hint">
          Tu rol ({session.roles.join(', ') || 'sin rol'}) no permite escritura: el
          backend responderá 403 aunque se envíe la petición.
        </div>
      )}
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
