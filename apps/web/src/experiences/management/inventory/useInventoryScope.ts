import { useMemo } from 'react'
import { useBusiness } from '../../organization/BusinessProvider.tsx'
import type { InventoryScope } from './inventory-api.ts'

/**
 * Escopo do estoque. Diferente de catálogo e ingredientes (da organização), o saldo pertence
 * à unidade de negócio: o OWNER usa a unidade selecionada; papéis com escopo de unidade usam
 * a selecionada se estiver atribuída, senão a primeira atribuída. As permissões só escolhem
 * a interface; o operations-service decide de novo em cada chamada.
 */
export function useInventoryScope(): {
  scope: InventoryScope | null
  missingUnit: boolean
  unitName: string | null
  canRead: boolean
  canManage: boolean
  canCount: boolean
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
    canRead: business.can('inventory.read'),
    canManage: business.can('inventory.manage'),
    canCount: business.can('inventory.count'),
  }
}
