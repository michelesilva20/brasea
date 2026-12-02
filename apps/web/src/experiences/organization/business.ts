import { readCsrfToken } from '../authentication/session.ts'

export type Organization = {
  id: string
  displayName: string
  businessType: string
  status: string
  countryCode: string
  defaultCurrency: string
  version: number
}

export type BusinessUnit = {
  id: string
  organizationId: string
  displayName: string
  city: string | null
  timeZone: string
  status: string
  version: number
}

export type BusinessRole = 'OWNER' | 'MANAGER' | 'CASHIER' | 'KITCHEN'

export type BusinessAccess = {
  profileId: string
  organizationId: string
  unitId: string | null
  role: BusinessRole
  scope: 'ORGANIZATION' | 'UNIT'
  catalogVersion: string
  permissions: string[]
  unitIds: string[]
}

export type MemberAccess = {
  id: string
  organizationId: string
  profileId: string
  displayName: string
  role: BusinessRole
  status: 'ACTIVE' | 'SUSPENDED'
  scope: 'ORGANIZATION' | 'UNIT'
  unitIds: string[]
  version: number
}

export function allows(permissions: string[] | undefined, permission: string) {
  return Boolean(permissions?.includes(permission))
}

export type OnboardingDraft = {
  displayName: string
  countryCode: string
  defaultCurrency: string
  businessType: string
  unitName: string
  city: string
  timeZone: string
}

export const BUSINESS_TYPES = [
  ['RESTAURANT', 'Restaurante'],
  ['BURGER_SHOP', 'Hamburgueria'],
  ['PIZZERIA', 'Pizzaria'],
  ['CAFE', 'Café'],
  ['BAKERY', 'Padaria'],
  ['BAR', 'Bar'],
  ['FOOD_TRUCK', 'Food truck'],
  ['DELIVERY_ONLY', 'Só entrega'],
  ['OTHER', 'Outro'],
] as const

type Failure = 'expired' | 'conflict' | 'invalid' | 'denied' | 'unavailable' | 'error'

export function listOrganizations(signal?: AbortSignal) {
  return request<Organization[]>('/api/v1/identity/organizations', { method: 'GET', signal })
}

export function readContext(organizationId: string, unitId: string | null, signal?: AbortSignal) {
  const path = unitId
    ? `/api/v1/identity/organizations/${organizationId}/units/${unitId}/context`
    : `/api/v1/identity/organizations/${organizationId}/context`
  return request<BusinessAccess>(path, { method: 'GET', signal })
}

export function listMembers(organizationId: string, signal?: AbortSignal) {
  return request<MemberAccess[]>(`/api/v1/identity/organizations/${organizationId}/members`, {
    method: 'GET',
    signal,
  })
}

export function updateMember(
  organizationId: string,
  member: MemberAccess,
  changes: {
    role: BusinessRole
    status: MemberAccess['status']
    unitIds: string[]
  },
) {
  return request<MemberAccess>(
    `/api/v1/identity/organizations/${organizationId}/members/${member.id}`,
    {
      method: 'PATCH',
      etag: `"${member.version}"`,
      body: JSON.stringify(changes),
    },
  )
}

export function listUnits(organizationId: string, signal?: AbortSignal) {
  return request<BusinessUnit[]>(`/api/v1/identity/organizations/${organizationId}/units`, {
    method: 'GET',
    signal,
  })
}

export function createOrganization(draft: OnboardingDraft, idempotencyKey: string) {
  return request<{ organization: Organization; firstUnit: BusinessUnit }>(
    '/api/v1/identity/organizations',
    {
      method: 'POST',
      idempotencyKey,
      body: JSON.stringify({
        organization: {
          displayName: draft.displayName,
          businessType: draft.businessType,
          countryCode: draft.countryCode,
          defaultCurrency: draft.defaultCurrency,
        },
        firstUnit: {
          displayName: draft.unitName,
          city: draft.city,
          timeZone: draft.timeZone,
        },
      }),
    },
  )
}

export function updateOrganization(organization: Organization, changes: Partial<Organization>) {
  return request<Organization>(`/api/v1/identity/organizations/${organization.id}`, {
    method: 'PATCH',
    etag: `"${organization.version}"`,
    body: JSON.stringify(changes),
  })
}

export function createUnit(
  organizationId: string,
  unit: { displayName: string; city: string; timeZone: string },
  idempotencyKey: string,
) {
  return request<BusinessUnit>(`/api/v1/identity/organizations/${organizationId}/units`, {
    method: 'POST',
    idempotencyKey,
    body: JSON.stringify(unit),
  })
}

export function updateUnit(unit: BusinessUnit, changes: Partial<BusinessUnit>) {
  return request<BusinessUnit>(
    `/api/v1/identity/organizations/${unit.organizationId}/units/${unit.id}`,
    { method: 'PATCH', etag: `"${unit.version}"`, body: JSON.stringify(changes) },
  )
}

export function newIdempotencyKey() {
  const bytes = crypto.getRandomValues(new Uint8Array(16))
  return `brasea-${Array.from(bytes, (byte) => byte.toString(16).padStart(2, '0')).join('')}`
}

async function request<T>(
  path: string,
  options: {
    method: 'GET' | 'POST' | 'PATCH'
    body?: string
    etag?: string
    idempotencyKey?: string
    signal?: AbortSignal
  },
): Promise<{ ok: true; body: T } | { ok: false; status: Failure }> {
  let response: Response
  try {
    const headers: Record<string, string> = { Accept: 'application/json' }
    if (options.method !== 'GET') headers['X-XSRF-TOKEN'] = readCsrfToken()
    if (options.body) headers['Content-Type'] = 'application/json'
    if (options.etag) headers['If-Match'] = options.etag
    if (options.idempotencyKey) headers['Idempotency-Key'] = options.idempotencyKey
    response = await fetch(path, {
      method: options.method,
      credentials: 'include',
      headers,
      body: options.body,
      signal: options.signal,
    })
  } catch {
    return { ok: false, status: 'unavailable' }
  }
  if (response.status === 401) return { ok: false, status: 'expired' }
  if (response.status === 409 || response.status === 412 || response.status === 428) {
    return { ok: false, status: 'conflict' }
  }
  if (response.status === 400) return { ok: false, status: 'invalid' }
  if (response.status === 403) return { ok: false, status: 'denied' }
  if (!response.ok) return { ok: false, status: 'error' }
  try {
    return { ok: true, body: (await response.json()) as T }
  } catch {
    return { ok: false, status: 'error' }
  }
}
