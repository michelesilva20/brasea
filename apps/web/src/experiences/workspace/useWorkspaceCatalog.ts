import { useMemo } from 'react'
import { useBusiness } from '../organization/BusinessProvider.tsx'
import { resolveCatalog } from './catalog.ts'

const noPermissions: string[] = []

export function useWorkspaceCatalog() {
  const business = useBusiness()
  const permissions =
    business.access.status === 'ready' ? business.access.permissions : noPermissions
  const hasOrganization =
    business.organizations.status === 'ready' && Boolean(business.organizationId)
  const hasUnit = business.units.status === 'ready' && Boolean(business.unitId)
  return useMemo(
    () => resolveCatalog({ permissions, hasOrganization, hasUnit }),
    [permissions, hasOrganization, hasUnit],
  )
}
