import { useState } from 'react'
import { knowledgeAgent, newConversationId, queryAgent } from '../api/agent'
import type { AgentResult, TokenUsage } from '../types'
import { formatTokens } from '../utils'

type Mode = 'cluster' | 'knowledge'

interface Turn {
  question: string
  result: AgentResult
}

const DEFAULTS: Record<Mode, string> = {
  cluster: '¿Qué pods con la etiqueta demo=jconf26 están fallando en el namespace apps y por qué?',
  knowledge: '¿Qué es OOMKilled y cómo se detecta?',
}

export default function ChatPanel({
  token,
  onUsage,
}: {
  token: string
  onUsage?: (usage: TokenUsage) => void
}) {
  const [mode, setMode] = useState<Mode>('cluster')
  const [message, setMessage] = useState(DEFAULTS.cluster)
  const [turn, setTurn] = useState<Turn | null>(null)
  const [conversationId, setConversationId] = useState(() => newConversationId())
  const [loading, setLoading] = useState(false)

  function switchMode(next: Mode) {
    if (next === mode) return
    setMessage(previous =>
      previous === DEFAULTS[mode] || !previous.trim() ? DEFAULTS[next] : previous,
    )
    setMode(next)
  }

  async function ask() {
    const question = message.trim()
    if (!question) return
    setLoading(true)
    const result =
      mode === 'knowledge'
        ? await knowledgeAgent(token, question, conversationId)
        : await queryAgent(token, question, conversationId)
    // Una sola ventana de resultado: cada consulta reemplaza la anterior.
    setTurn({ question, result })
    if (result.ok && result.data?.tokens) onUsage?.(result.data.tokens)
    setLoading(false)
  }

  function resetConversation() {
    setTurn(null)
    setConversationId(newConversationId())
  }

  return (
    <section className="panel stack">
      <h2>
        {mode === 'cluster'
          ? 'Agente de lectura · POST /query'
          : 'Conocimiento · POST /knowledge (RAG)'}
      </h2>

      <div className="mode-switch">
        <button
          className={mode === 'cluster' ? 'active' : ''}
          onClick={() => switchMode('cluster')}
          disabled={loading}
        >
          Clúster (MCP+BD)
        </button>
        <button
          className={mode === 'knowledge' ? 'active' : ''}
          onClick={() => switchMode('knowledge')}
          disabled={loading}
        >
          Conocimiento (RAG)
        </button>
      </div>

      <p className="hint">
        {mode === 'cluster'
          ? 'Datos del clúster vía MCP y snapshot en la BD. La memoria (caché) evita pagar tokens en preguntas repetidas.'
          : 'Responde desde los 8 documentos de Kubernetes indexados en pgvector (Gemini embeddings). Cita la fuente.'}
      </p>

      <textarea
        value={message}
        onChange={event => setMessage(event.target.value)}
        placeholder={
          mode === 'cluster'
            ? 'Pregunta sobre el clúster'
            : 'Pregunta sobre fundamentos de Kubernetes'
        }
      />
      <div className="row">
        <button className="primary" onClick={ask} disabled={loading || !message.trim()}>
          {loading
            ? mode === 'cluster' ? 'Consultando el clúster…' : 'Consultando documentos…'
            : mode === 'cluster' ? 'Consultar' : 'Preguntar'}
        </button>
        <button onClick={resetConversation} disabled={loading}>Nueva conversación</button>
        <span className="hint">memoria {conversationId.slice(0, 8)}</span>
      </div>

      <div className="legend">
        <span className="legend-title">tokens</span>
        <span>entrada</span>
        <span>salida</span>
        <span>total</span>
      </div>

      {turn && (
        <article className="turn">
          <div className="q">› {turn.question}</div>

          {turn.result.ok && turn.result.data?.tokens && (
            <div className={`token-badge ${turn.result.data.cache === 'HIT' ? 'hit' : 'miss'}`}>
              <span className="badge-metric">
                <span className="badge-label">entrada</span>
                <span>{formatTokens(turn.result.data.tokens.input)}</span>
              </span>
              <span className="badge-metric">
                <span className="badge-label">salida</span>
                <span>{formatTokens(turn.result.data.tokens.output)}</span>
              </span>
              <span className="badge-metric">
                <span className="badge-label">total</span>
                <span className="badge-total">{formatTokens(turn.result.data.tokens.total)}</span>
              </span>
            </div>
          )}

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
      )}
    </section>
  )
}
