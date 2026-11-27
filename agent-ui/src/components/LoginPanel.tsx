import { useState } from 'react'
import type { FormEvent } from 'react'
import { login } from '../api/keycloak'
import type { Session } from '../types'

const PRESETS = [
  { username: 'developer', label: 'developer · solo lectura' },
  { username: 'operator', label: 'operator · lectura + escritura' },
  { username: 'sre', label: 'sre · lectura + escritura' },
]

export default function LoginPanel({ onLogin }: { onLogin: (session: Session) => void }) {
  const [username, setUsername] = useState('operator')
  const [password, setPassword] = useState('jconf2026')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  async function submit(event: FormEvent) {
    event.preventDefault()
    setLoading(true)
    setError('')
    try {
      onLogin(await login(username, password))
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : String(cause))
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="login-wrap">
      <p className="login-title">
        Autentícate contra Keycloak (realm <b>jconf</b>) para consultar el clúster a
        través del agente. La ruta <code>/realms</code> la resuelve el Gateway API.
      </p>
      <form className="panel stack" onSubmit={submit}>
        <h2>Login · Keycloak</h2>
        <div className="presets">
          {PRESETS.map(preset => (
            <button
              type="button"
              key={preset.username}
              onClick={() => {
                setUsername(preset.username)
                setPassword('jconf2026')
              }}
            >
              {preset.label}
            </button>
          ))}
        </div>
        <label className="field">
          Usuario
          <input
            type="text"
            value={username}
            onChange={event => setUsername(event.target.value)}
            autoComplete="username"
          />
        </label>
        <label className="field">
          Contraseña
          <input
            type="password"
            value={password}
            onChange={event => setPassword(event.target.value)}
            autoComplete="current-password"
          />
        </label>
        {error && <div className="error-box">{error}</div>}
        <button className="primary" disabled={loading || !username || !password}>
          {loading ? 'Autenticando…' : 'Entrar'}
        </button>
        <div className="hint">
          Password grant solo para la demo. En producción sería authorization-code + PKCE.
        </div>
      </form>
    </div>
  )
}
