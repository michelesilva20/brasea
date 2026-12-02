import { readCsrfToken } from '../authentication/session.ts'

export type UserProfile = {
  id: string
  displayName: string
  email: string | null
  emailVerified: boolean
  status: 'ACTIVE' | 'SUSPENDED'
  createdAt: string
  updatedAt: string
  version: number
}

export type ProfileView = {
  profile: UserProfile
  etag: string
}

export type ProfileSnapshot =
  | { status: 'loading' }
  | { status: 'missing' }
  | ({ status: 'ready' } & ProfileView)
  | ({ status: 'suspended' } & ProfileView)
  | { status: 'unavailable' }
  | { status: 'expired' }
  | { status: 'conflict' }
  | { status: 'invalid' }
  | { status: 'error' }

const PROFILE_PATH = '/api/v1/identity/profiles/me'

export function readProfile(signal?: AbortSignal) {
  return send('GET', undefined, undefined, signal)
}

export function ensureProfile() {
  return send('PUT')
}

export function updateProfile(displayName: string, etag: string) {
  return send('PATCH', JSON.stringify({ displayName }), etag)
}

async function send(
  method: 'GET' | 'PUT' | 'PATCH',
  body?: string,
  etag?: string,
  signal?: AbortSignal,
): Promise<ProfileSnapshot> {
  let response: Response
  try {
    const headers: Record<string, string> = { Accept: 'application/json' }
    if (method !== 'GET') headers['X-XSRF-TOKEN'] = readCsrfToken()
    if (body) headers['Content-Type'] = 'application/json'
    if (etag) headers['If-Match'] = etag
    response = await fetch(PROFILE_PATH, { method, credentials: 'include', headers, body, signal })
  } catch {
    return { status: 'unavailable' }
  }
  if (response.status === 401) return { status: 'expired' }
  if (response.status === 404) return { status: 'missing' }
  if (response.status === 412 || response.status === 428) return { status: 'conflict' }
  if (response.status === 400 || response.status === 403) return { status: 'invalid' }
  if (!response.ok) return { status: 'error' }
  let payload: unknown
  try {
    payload = await response.json()
  } catch {
    return { status: 'error' }
  }
  const profile = parseProfile(payload)
  if (!profile) return { status: 'error' }
  const view = { profile, etag: response.headers.get('ETag') ?? `"${profile.version}"` }
  return profile.status === 'SUSPENDED'
    ? { status: 'suspended', ...view }
    : { status: 'ready', ...view }
}

function parseProfile(value: unknown): UserProfile | null {
  if (typeof value !== 'object' || value === null) return null
  const body = value as Record<string, unknown>
  if (typeof body.id !== 'string' || typeof body.displayName !== 'string') return null
  if (body.status !== 'ACTIVE' && body.status !== 'SUSPENDED') return null
  if (
    typeof body.version !== 'number' ||
    typeof body.createdAt !== 'string' ||
    typeof body.updatedAt !== 'string'
  ) {
    return null
  }
  return {
    id: body.id,
    displayName: body.displayName,
    email: typeof body.email === 'string' ? body.email : null,
    emailVerified: body.emailVerified === true,
    status: body.status,
    createdAt: body.createdAt,
    updatedAt: body.updatedAt,
    version: body.version,
  }
}

export function initials(name: string) {
  return name
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((part) => part.charAt(0))
    .join('')
    .toUpperCase()
}
