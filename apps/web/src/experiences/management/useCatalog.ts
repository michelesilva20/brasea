import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { useBusiness } from '../organization/BusinessProvider.tsx'
import type { CatalogFailure, CatalogResult, CatalogScope } from './catalog-api.ts'

/** Escopo do catálogo: catalog.read para consultar, catalog.manage para alterar. */
export function useCatalogScope() {
  return useManagementScope('catalog.read', 'catalog.manage')
}

/**
 * Escopo de Management a partir do contexto já validado pelo Identity. Catálogo e
 * ingredientes são da organização; papéis com escopo de unidade enviam a unidade
 * selecionada. As permissões aqui só escolhem a interface: o operations-service decide
 * de novo em cada chamada.
 */
export function useManagementScope(
  readPermission: string,
  managePermission: string,
): {
  scope: CatalogScope | null
  canRead: boolean
  canManage: boolean
} {
  const business = useBusiness()
  const access = business.access
  const organizationId = business.organizationId
  const unitScoped = access.status === 'ready' && access.scope === 'UNIT'
  // Papéis subordinados não listam unidades no Identity; a unidade vem do contexto
  // autorizado (unitIds). O operations-service revalida a unidade em cada chamada.
  const assigned = access.status === 'ready' ? (access.unitIds[0] ?? null) : null
  const selected =
    business.unitId && access.status === 'ready' && access.unitIds.includes(business.unitId)
      ? business.unitId
      : assigned
  const unitId = unitScoped ? selected : null
  const scope = useMemo(
    () =>
      organizationId && access.status === 'ready' && (!unitScoped || unitId)
        ? { organizationId, unitId }
        : null,
    [organizationId, unitId, unitScoped, access.status],
  )
  return {
    scope,
    canRead: business.can(readPermission),
    canManage: business.can(managePermission),
  }
}

export type Remote<T> =
  | { status: 'idle' }
  | { status: 'loading'; previous: T | null }
  | { status: 'ready'; data: T }
  | { status: 'failed'; failure: CatalogFailure }

/**
 * Consulta remota cancelável. A chave inclui organização e unidade: ao trocar de contexto,
 * o dado anterior é descartado (não é mostrado como atual) e a requisição antiga é
 * abortada. Respostas fora de ordem são ignoradas pelo número de sequência.
 */
export function useRemote<T>(
  key: string | null,
  load: (signal: AbortSignal) => Promise<CatalogResult<T>>,
) {
  const [entry, setEntry] = useState<{
    key: string
    value: { status: 'ready'; data: T } | { status: 'failed'; failure: CatalogFailure }
  } | null>(null)
  const [tick, setTick] = useState(0)
  const loader = useRef(load)
  const requestKey = key ? `${key}#${tick}` : null

  useEffect(() => {
    loader.current = load
  })

  useEffect(() => {
    if (!requestKey) return
    const controller = new AbortController()
    void loader.current(controller.signal).then((result) => {
      // A requisição abortada (troca de chave ou de contexto) nunca grava estado.
      if (controller.signal.aborted) return
      if (result.ok) {
        setEntry({ key: requestKey, value: { status: 'ready', data: result.body } })
      } else if (result.failure.kind !== 'aborted') {
        setEntry({ key: requestKey, value: { status: 'failed', failure: result.failure } })
      }
    })
    return () => controller.abort()
  }, [requestKey])

  const reload = useCallback(() => setTick((value) => value + 1), [])
  let state: Remote<T>
  if (!requestKey) {
    state = { status: 'idle' }
  } else if (entry?.key === requestKey) {
    state = entry.value
  } else {
    // Enquanto carrega, só reaproveita o dado anterior do mesmo tenant.
    const sameTenant = entry !== null && tenantOf(entry.key) === tenantOf(requestKey)
    state = {
      status: 'loading',
      previous: sameTenant && entry.value.status === 'ready' ? entry.value.data : null,
    }
  }
  return { state, reload }
}

function tenantOf(key: string) {
  return key.split('|')[0] ?? ''
}

export function scopeKey(scope: CatalogScope | null, ...parts: Array<string | number>) {
  if (!scope) return null
  return [`${scope.organizationId}:${scope.unitId ?? '-'}`, ...parts].join('|')
}

export function newIdempotencyKey() {
  const bytes = crypto.getRandomValues(new Uint8Array(16))
  return `brasea-${Array.from(bytes, (byte) => byte.toString(16).padStart(2, '0')).join('')}`
}
