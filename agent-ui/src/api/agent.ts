import { newTraceparent } from './traceparent'
import type { AgentResult } from '../types'

const API_BASE = '/jconfperu/api/v1/agent-ai-quarkus'

async function call(path: string, token: string, body: unknown): Promise<AgentResult> {
  const tp = newTraceparent()
  try {
    const response = await fetch(`${API_BASE}${path}`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`,
        traceparent: tp.header,
      },
      body: JSON.stringify(body),
    })

    const json = await response.json().catch(() => ({}))

    if (response.ok) {
      return { ok: true, traceId: tp.traceId, data: json.data }
    }

    return {
      ok: false,
      traceId: tp.traceId,
      error: {
        status: response.status,
        error: json.error ?? 'Error',
        message: json.message ?? `HTTP ${response.status}`,
        path: json.path ?? path,
        traceId: tp.traceId,
      },
    }
  } catch (cause) {
    return {
      ok: false,
      traceId: tp.traceId,
      error: {
        status: 0,
        error: 'Network',
        message: cause instanceof Error ? cause.message : String(cause),
        path,
        traceId: tp.traceId,
      },
    }
  }
}

/** Identificador de conversación para la memoria persistente (por usuario). */
export function newConversationId(): string {
  return globalThis.crypto?.randomUUID?.() ?? Math.random().toString(36).slice(2)
}

export function queryAgent(token: string, message: string, conversationId: string): Promise<AgentResult> {
  return call('/query', token, { message, conversationId })
}

export function operateAgent(
  token: string,
  message: string,
  confirm: boolean,
  conversationId: string,
): Promise<AgentResult> {
  return call('/operate', token, { message, confirm, conversationId })
}

export function knowledgeAgent(token: string, message: string, conversationId: string): Promise<AgentResult> {
  return call('/knowledge', token, { message, conversationId })
}
