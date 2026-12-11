import { readCsrfToken } from '../authentication/session.ts'

/**
 * Cliente HTTP comum de Management (catálogo e ingredientes). Sessão pelo BFF: cookie com
 * `credentials: include`, CSRF nas escritas, If-Match e Idempotency-Key quando o contrato
 * pede. Nenhum token no navegador. Cada falha vira um tipo, nunca um dado antigo.
 */

export type RecordStatus = 'ACTIVE' | 'ARCHIVED'
export type StatusFilter = RecordStatus | 'ALL'

export type PageOf<T> = {
  items: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

/** Contexto autorizado no servidor. unitId só segue para papéis com escopo de unidade. */
export type ManagementScope = { organizationId: string; unitId: string | null }

export type ManagementFailure =
  | { kind: 'expired' }
  | { kind: 'denied'; code: string }
  | { kind: 'not-found'; code: string }
  | { kind: 'conflict'; code: string; detail: string }
  | { kind: 'version'; code: string }
  | { kind: 'invalid'; code: string; detail: string }
  | { kind: 'unavailable'; code: string }
  | { kind: 'aborted' }
  | { kind: 'error' }

export type ManagementResult<T> =
  { ok: true; body: T; replayed?: boolean } | { ok: false; failure: ManagementFailure }

const BASE = '/api/v1/operations/organizations'

export function scopedPath(scope: ManagementScope, suffix: string, params?: URLSearchParams) {
  const query = params ?? new URLSearchParams()
  if (scope.unitId) query.set('unitId', scope.unitId)
  const text = query.toString()
  return `${BASE}/${encodeURIComponent(scope.organizationId)}${suffix}${text ? `?${text}` : ''}`
}

export async function request<T>(
  url: string,
  options: {
    method: 'GET' | 'POST' | 'PATCH' | 'PUT'
    body?: string
    etag?: string
    idempotencyKey?: string
    signal?: AbortSignal | undefined
  },
): Promise<ManagementResult<T>> {
  let response: Response
  try {
    const headers: Record<string, string> = { Accept: 'application/json' }
    if (options.method !== 'GET') headers['X-XSRF-TOKEN'] = readCsrfToken()
    if (options.body) headers['Content-Type'] = 'application/json'
    if (options.etag) headers['If-Match'] = options.etag
    if (options.idempotencyKey) headers['Idempotency-Key'] = options.idempotencyKey
    response = await fetch(url, {
      method: options.method,
      credentials: 'include',
      headers,
      body: options.body,
      signal: options.signal,
    })
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') {
      return { ok: false, failure: { kind: 'aborted' } }
    }
    return { ok: false, failure: { kind: 'unavailable', code: 'NETWORK' } }
  }
  if (response.ok) {
    // 204 (retirada do cardápio) não tem corpo: o resultado é só o sucesso.
    if (response.status === 204) {
      return {
        ok: true,
        body: undefined as T,
        replayed: response.headers.get('Idempotent-Replayed') === 'true',
      }
    }
    try {
      return {
        ok: true,
        body: (await response.json()) as T,
        replayed: response.headers.get('Idempotent-Replayed') === 'true',
      }
    } catch {
      return { ok: false, failure: { kind: 'error' } }
    }
  }
  const problem = await readProblem(response)
  switch (response.status) {
    case 401:
      return { ok: false, failure: { kind: 'expired' } }
    case 403:
      return { ok: false, failure: { kind: 'denied', code: problem.code } }
    case 404:
      return { ok: false, failure: { kind: 'not-found', code: problem.code } }
    case 409:
      return {
        ok: false,
        failure: { kind: 'conflict', code: problem.code, detail: problem.detail },
      }
    case 412:
    case 428:
      return { ok: false, failure: { kind: 'version', code: problem.code } }
    case 400:
      return { ok: false, failure: { kind: 'invalid', code: problem.code, detail: problem.detail } }
    case 502:
    case 503:
    case 504:
      return { ok: false, failure: { kind: 'unavailable', code: problem.code } }
    default:
      return { ok: false, failure: { kind: 'error' } }
  }
}

async function readProblem(response: Response) {
  try {
    const body = (await response.json()) as { code?: unknown; detail?: unknown }
    return {
      code: typeof body.code === 'string' ? body.code : '',
      detail: typeof body.detail === 'string' ? body.detail : '',
    }
  } catch {
    return { code: '', detail: '' }
  }
}
