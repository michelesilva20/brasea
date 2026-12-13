import { useMemo } from 'react'
import { useBusiness } from '../../organization/BusinessProvider.tsx'
import type { MenuScope } from './menu-api.ts'

/**
 * Escopo do cardápio. Como o estoque, o cardápio pertence à unidade de negócio: o OWNER usa
 * a unidade selecionada; papéis com escopo de unidade usam a selecionada se estiver
 * atribuída, senão a primeira atribuída. As permissões só escolhem a interface; o
 * operations-service decide de novo em cada chamada.
 */
export function useMenuScope(): {
  scope: MenuScope | null
  missingUnit: boolean
  unitName: string | null
  canRead: boolean
  canManage: boolean
  canPause: boolean
  canReadCosts: boolean
} {
  const business = useBusiness()
  const access = business.access
  const organizationId = business.organizationId
  const ready = access.status === 'ready'
  let unitId: string | null = null
  if (access.status === 'ready') {
    if (access.scope === 'UNIT') {
      unitId =
        business.unitId && access.unitIds.includes(business.unitId)
          ? business.unitId
          : (access.unitIds[0] ?? null)
    } else {
      unitId = business.unitId
    }
  }
  const scope = useMemo(
    () => (organizationId && ready && unitId ? { organizationId, unitId } : null),
    [organizationId, unitId, ready],
  )
  const units = business.units.status === 'ready' ? business.units.items : []
  return {
    scope,
    missingUnit: ready && !unitId,
    unitName: units.find((item) => item.id === unitId)?.displayName ?? null,
    canRead: business.can('menu.read'),
    canManage: business.can('menu.manage'),
    canPause: business.can('menu.availability'),
    canReadCosts: business.can('costs.read'),
  }
}
