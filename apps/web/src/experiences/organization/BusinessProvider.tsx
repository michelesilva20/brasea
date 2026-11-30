import { createContext, useContext, useEffect, useState, type ReactNode } from 'react'
import { useProfile } from '../account/ProfileProvider.tsx'
import { listOrganizations, listUnits, type BusinessUnit, type Organization } from './business.ts'

type Load<T> =
  { status: 'idle' | 'loading' | 'error' | 'expired' } | { status: 'ready'; items: T[] }

type BusinessState = {
  organizations: Load<Organization>
  units: Load<BusinessUnit>
  organizationId: string | null
  unitId: string | null
  selectOrganization: (id: string) => void
  selectUnit: (id: string) => void
  refresh: () => Promise<void>
}

const BusinessContext = createContext<BusinessState | null>(null)
const ORGANIZATION_KEY = 'brasea.organization'
const UNIT_KEY = 'brasea.unit'

export function BusinessProvider({ children }: { children: ReactNode }) {
  const { snapshot } = useProfile()
  const [organizations, setOrganizations] = useState<Load<Organization>>({ status: 'idle' })
  const [units, setUnits] = useState<Load<BusinessUnit>>({ status: 'idle' })
  const [organizationId, setOrganizationId] = useState<string | null>(null)
  const [unitId, setUnitId] = useState<string | null>(null)
  const [tick, setTick] = useState(0)

  async function refresh() {
    if (snapshot.status !== 'ready') return
    setOrganizations({ status: 'loading' })
    const listed = await listOrganizations()
    if (!listed.ok) {
      setOrganizations({ status: listed.status === 'expired' ? 'expired' : 'error' })
      return
    }
    const items = Array.isArray(listed.body) ? listed.body.filter(isOrganization) : []
    setOrganizations({ status: 'ready', items })
    const stored = window.localStorage.getItem(ORGANIZATION_KEY)
    const next =
      stored && items.some((item) => item.id === stored) ? stored : (items[0]?.id ?? null)
    setOrganizationId(next)
    setTick((current) => current + 1)
  }

  useEffect(() => {
    const controller = new AbortController()
    if (snapshot.status !== 'ready') return
    listOrganizations(controller.signal).then((listed) => {
      if (controller.signal.aborted) return
      if (!listed.ok) {
        setOrganizations({ status: listed.status === 'expired' ? 'expired' : 'error' })
        return
      }
      const items = Array.isArray(listed.body) ? listed.body.filter(isOrganization) : []
      setOrganizations({ status: 'ready', items })
      const stored = window.localStorage.getItem(ORGANIZATION_KEY)
      const next =
        stored && items.some((item) => item.id === stored) ? stored : (items[0]?.id ?? null)
      setOrganizationId(next)
      if (!next) {
        setUnits({ status: 'ready', items: [] })
        setUnitId(null)
      }
    })
    return () => controller.abort()
  }, [snapshot])

  useEffect(() => {
    if (!organizationId) return
    window.localStorage.setItem(ORGANIZATION_KEY, organizationId)
    const controller = new AbortController()
    listUnits(organizationId, controller.signal).then((listed) => {
      if (controller.signal.aborted) return
      if (!listed.ok) {
        setUnits({ status: listed.status === 'expired' ? 'expired' : 'error' })
        return
      }
      const items = Array.isArray(listed.body)
        ? listed.body.filter((item) => isUnit(item) && item.organizationId === organizationId)
        : []
      setUnits({ status: 'ready', items })
      const stored = window.localStorage.getItem(UNIT_KEY)
      const next =
        stored && items.some((item) => item.id === stored) ? stored : (items[0]?.id ?? null)
      setUnitId(next)
    })
    return () => controller.abort()
  }, [organizationId, tick])

  function selectOrganization(id: string) {
    setOrganizationId(id)
    setUnitId(null)
    setUnits({ status: 'loading' })
    window.localStorage.removeItem(UNIT_KEY)
  }

  function selectUnit(id: string) {
    setUnitId(id)
    window.localStorage.setItem(UNIT_KEY, id)
  }

  return (
    <BusinessContext.Provider
      value={{
        organizations,
        units,
        organizationId,
        unitId,
        selectOrganization,
        selectUnit,
        refresh,
      }}
    >
      {children}
    </BusinessContext.Provider>
  )
}

export function useBusiness() {
  const value = useContext(BusinessContext)
  if (!value) throw new Error('O contexto empresarial só existe na área autenticada.')
  return value
}

function isOrganization(value: Organization) {
  return typeof value?.id === 'string' && typeof value.displayName === 'string'
}

function isUnit(value: BusinessUnit) {
  return typeof value?.id === 'string' && value.organizationId.length > 0
}
