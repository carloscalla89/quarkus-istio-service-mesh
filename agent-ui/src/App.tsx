import { useState } from 'react'
import LoginPanel from './components/LoginPanel'
import ChatPanel from './components/ChatPanel'
import OperatePanel from './components/OperatePanel'
import ClusterStatus from './components/ClusterStatus'
import type { Session } from './types'

export default function App() {
  const [session, setSession] = useState<Session | null>(null)

  return (
    <div className="app">
      <header className="topbar">
        <div className="brand">
          <h1>JConf Perú 2026</h1>
          <span className="tag">MCP · Kubernetes · Gemini</span>
        </div>
        {session && (
          <div className="session">
            <span>{session.username}</span>
            <span className={`badge-role ${session.roles.includes('developer') ? 'dev' : ''}`}>
              {session.roles.join(', ') || 'sin rol'}
            </span>
            <button onClick={() => setSession(null)}>Salir</button>
          </div>
        )}
      </header>

      {!session ? (
        <LoginPanel onLogin={setSession} />
      ) : (
        <div className="grid">
          <ChatPanel token={session.token} />
          <div className="stack">
            <ClusterStatus token={session.token} />
            <OperatePanel session={session} />
          </div>
        </div>
      )}
    </div>
  )
}
