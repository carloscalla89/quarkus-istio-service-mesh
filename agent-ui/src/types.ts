export interface TokenUsage {
  input: number
  output: number
  total: number
}

export interface AgentAnswer {
  agent: string
  answer: string
  conversationId?: string
  cache?: 'HIT' | 'MISS' | 'NONE' | string
  tokens?: TokenUsage
}

export interface ApiError {
  status: number
  error: string
  message: string
  path: string
  traceId: string
}

export interface AgentResult {
  ok: boolean
  traceId: string
  data?: AgentAnswer
  error?: ApiError
}

export interface Session {
  token: string
  username: string
  roles: string[]
}
