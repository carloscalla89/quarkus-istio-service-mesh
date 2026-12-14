import { useState } from 'react'
import LoginPanel from './components/LoginPanel'
import ChatPanel from './components/ChatPanel'
import OperatePanel from './components/OperatePanel'
import type { Session, TokenUsage } from './types'
import { formatTokens } from './utils'

export default function App() {
  const [session, setSession] = useState<Session | null>(null)
  const [usage, setUsage] = useState({ input: 0, output: 0 })

  function addUsage(partial: TokenUsage) {
    setUsage(previous => ({
      input: previous.input + partial.input,
      output: previous.output + partial.output,
    }))
  }

  function logout() {
    setSession(null)
    setUsage({ input: 0, output: 0 })
  }

  const canWrite = session
    ? session.roles.includes('operator') || session.roles.includes('sre')
    : false

  return (
    <div className="app">
      <header className="topbar">
        <div className="brand">
          <h1>JConf Perú 2026</h1>
          <span className="tag">MCP · Kubernetes · Gemini</span>
        </div>
        {session && (
          <div className="session">
            <span className="token-total">
              sesión ↑{formatTokens(usage.input)} ↓{formatTokens(usage.output)}
            </span>
            <span>{session.username}</span>
            <span className={`badge-role ${session.roles.includes('developer') ? 'dev' : ''}`}>
              {session.roles.join(', ') || 'sin rol'}
            </span>
            <button onClick={logout}>Salir</button>
          </div>
        )}
      </header>

      {!session ? (
        <LoginPanel onLogin={setSession} />
      ) : (
        <div className="single-column">
          <ChatPanel token={session.token} onUsage={addUsage} />
          {canWrite && <OperatePanel session={session} onUsage={addUsage} />}
        </div>
      )}
    </div>
  )
}
