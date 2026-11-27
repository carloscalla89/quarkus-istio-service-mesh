export interface AgentAnswer {
  agent: string
  answer: string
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
