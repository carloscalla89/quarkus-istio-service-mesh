import type { Session } from '../types'

const REALM = 'jconf'
const CLIENT_ID = 'agent-ai-client'

/**
 * Login por password grant contra Keycloak (igual que Postman).
 * En el clúster la ruta `/realms/...` la enruta el Gateway API al servicio de
 * Keycloak, por lo que la SPA siempre habla contra su propio origin.
 */
export async function login(username: string, password: string): Promise<Session> {
  const body = new URLSearchParams({
    grant_type: 'password',
    client_id: CLIENT_ID,
    username,
    password,
  })

  const response = await fetch(`/realms/${REALM}/protocol/openid-connect/token`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body,
  })

  if (!response.ok) {
    if (response.status === 401) {
      throw new Error('Usuario o contraseña inválidos')
    }
    const text = await response.text()
    throw new Error(`Keycloak respondió ${response.status}: ${text.slice(0, 160)}`)
  }

  const json = await response.json()
  const token: string = json.access_token
  const payload = decodeJwt(token)
  const roles: string[] = payload?.realm_access?.roles ?? []
  return { token, username: payload?.preferred_username ?? username, roles }
}

function decodeJwt(token: string): any {
  const part = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
  const padded = part + '='.repeat((4 - (part.length % 4)) % 4)
  return JSON.parse(atob(padded))
}
