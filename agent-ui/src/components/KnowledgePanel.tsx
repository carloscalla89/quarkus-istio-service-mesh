import { useState } from 'react'
import { newConversationId, knowledgeAgent } from '../api/agent'
import type { AgentResult, TokenUsage } from '../types'
import { formatTokens } from '../utils'

interface Turn {
  question: string
  result: AgentResult
}

const DEFAULT_QUESTION = '¿Qué es OOMKilled y cómo se detecta?'

export default function KnowledgePanel({
  token,
  onUsage,
}: {
  token: string
  onUsage?: (usage: TokenUsage) => void
}) {
  const [message, setMessage] = useState(DEFAULT_QUESTION)
  const [turns, setTurns] = useState<Turn[]>([])
  const [conversationId, setConversationId] = useState(() => newConversationId())
  const [loading, setLoading] = useState(false)

  async function ask() {
    const question = message.trim()
    if (!question) return
    setLoading(true)
    const result = await knowledgeAgent(token, question, conversationId)
    setTurns(previous => [{ question, result }, ...previous].slice(0, 6))
    if (result.ok && result.data?.tokens) onUsage?.(result.data.tokens)
    setLoading(false)
  }

  function resetConversation() {
    setTurns([])
    setConversationId(newConversationId())
  }

  return (
    <section className="panel stack">
      <h2>Conocimiento · POST /knowledge (RAG)</h2>
      <textarea
        value={message}
        onChange={event => setMessage(event.target.value)}
        placeholder="Pregunta sobre fundamentos de Kubernetes"
      />
      <div className="row">
        <button className="primary" onClick={ask} disabled={loading || !message.trim()}>
          {loading ? 'Consultando documentos…' : 'Preguntar'}
        </button>
        <button onClick={resetConversation} disabled={loading}>Nueva conversación</button>
        <span className="hint">RAG · pgvector · memoria {conversationId.slice(0, 8)}</span>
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
              {turn.result.data?.tokens && (
                <span className="tokens">
                  {' '}· ↑{formatTokens(turn.result.data.tokens.input)} ↓{formatTokens(turn.result.data.tokens.output)}
                </span>
              )}
              {turn.result.data?.cache === 'HIT' && (
                <span className="cache-hit"> · CACHE HIT · 0 tokens</span>
              )}
            </div>
          </article>
        ))}
      </div>
    </section>
  )
}
