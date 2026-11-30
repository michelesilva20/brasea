export type SessionSnapshot =
  | { status: 'loading' }
  | { status: 'unauthenticated' }
  | { status: 'authenticated'; subject: string; displayName: string }
  | { status: 'expired' }
  | { status: 'unavailable' }
  | { status: 'error' }

export const LOGIN_START = '/oauth2/authorization/keycloak'

let pending: Promise<SessionSnapshot> | null = null

export function loadSession(force = false) {
  if (force) pending = null
  if (!pending) {
    const request = readSession().finally(() => {
      if (pending === request) pending = null
    })
    pending = request
  }
  return pending
}

export async function readSession(signal?: AbortSignal): Promise<SessionSnapshot> {
  let response: Response
  try {
    response = await fetch('/api/v1/auth/session', {
      credentials: 'include',
      headers: { Accept: 'application/json' },
      signal,
    })
  } catch {
    return { status: 'unavailable' }
  }
  if (response.status === 401) return { status: 'expired' }
  if (!response.ok) return { status: 'error' }
  let body: unknown
  try {
    body = await response.json()
  } catch {
    return { status: 'error' }
  }
  if (!isRecord(body) || body.authenticated === false) return { status: 'unauthenticated' }
  if (body.authenticated === true && typeof body.subject === 'string' && body.subject.length > 0) {
    const displayName =
      typeof body.displayName === 'string' && body.displayName.length > 0
        ? body.displayName
        : body.subject
    return { status: 'authenticated', subject: body.subject, displayName }
  }
  return { status: 'error' }
}

export function readCsrfToken() {
  const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]+)/)
  return match?.[1] ? decodeURIComponent(match[1]) : ''
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null
}
