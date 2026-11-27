import { useState } from 'react'
import { queryAgent } from '../api/agent'
import type { AgentResult } from '../types'

interface Turn {
  question: string
  result: AgentResult
}

const DEFAULT_QUESTION =
  '¿Qué pods con la etiqueta demo=jconf26 están fallando en el namespace apps y por qué?'

export default function ChatPanel({ token }: { token: string }) {
  const [message, setMessage] = useState(DEFAULT_QUESTION)
  const [turns, setTurns] = useState<Turn[]>([])
  const [loading, setLoading] = useState(false)

  async function ask() {
    const question = message.trim()
    if (!question) return
    setLoading(true)
    const result = await queryAgent(token, question)
    setTurns(previous => [{ question, result }, ...previous].slice(0, 6))
    setLoading(false)
  }

  return (
    <section className="panel stack">
      <h2>Agente de lectura · POST /query</h2>
      <textarea
        value={message}
        onChange={event => setMessage(event.target.value)}
        placeholder="Pregunta en lenguaje natural sobre el clúster"
      />
      <div className="row">
        <button className="primary" onClick={ask} disabled={loading || !message.trim()}>
          {loading ? 'Consultando el clúster…' : 'Consultar'}
        </button>
        <span className="hint">MCP → k8s-mcp-read (solo lectura)</span>
      </div>

      <div className="chat-log">
        {turns.map((turn, index) => (
          <article className="turn" key={index}>
            <div className="q">› {turn.question}</div>
            {turn.result.ok ? (
              <div className="a answer">{turn.result.data?.answer}</div>
            ) : (
              <div className="error-box">
                [{turn.result.error?.status}] {turn.result.error?.message}
              </div>
            )}
            <div className="meta">
              trace_id <span className="trace">{turn.result.traceId}</span> · agente{' '}
              {turn.result.data?.agent ?? '—'}
            </div>
          </article>
        ))}
      </div>
    </section>
  )
}
