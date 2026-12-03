import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useRef,
  useState,
  type ReactNode,
} from 'react'
import { useProfile } from '../account/ProfileProvider.tsx'
import {
  allows,
  listOrganizations,
  listUnits,
  readContext,
  type BusinessAccess,
  type BusinessUnit,
  type Organization,
} from './business.ts'

type Load<T> =
  { status: 'idle' | 'loading' | 'error' | 'expired' } | { status: 'ready'; items: T[] }

type AccessState =
  | { status: 'idle' | 'loading' | 'error' | 'expired' | 'denied'; permissions: string[] }
  | ({ status: 'ready'; permissions: string[] } & BusinessAccess)

type BusinessState = {
  organizations: Load<Organization>
  units: Load<BusinessUnit>
  access: AccessState
  organizationId: string | null
  unitId: string | null
  selectOrganization: (id: string) => void
  selectUnit: (id: string) => void
  refresh: () => Promise<void>
  can: (permission: string) => boolean
}

const BusinessContext = createContext<BusinessState | null>(null)
const ORGANIZATION_KEY = 'brasea.organization'
const UNIT_KEY = 'brasea.unit'

function preferredOrganization(items: Organization[]) {
  const stored = window.localStorage.getItem(ORGANIZATION_KEY)
  return stored && items.some((item) => item.id === stored) ? stored : (items[0]?.id ?? null)
}

export function BusinessProvider({ children }: { children: ReactNode }) {
  const { snapshot } = useProfile()
  const [organizations, setOrganizations] = useState<Load<Organization>>({ status: 'idle' })
  const [units, setUnits] = useState<Load<BusinessUnit>>({ status: 'idle' })
  const [organizationId, setOrganizationId] = useState<string | null>(null)
  const [unitId, setUnitId] = useState<string | null>(null)
  const [access, setAccess] = useState<AccessState>({ status: 'idle', permissions: [] })
  const [tick, setTick] = useState(0)
  const selectedOrganization = useRef<string | null>(null)

  const chooseOrganization = useCallback((items: Organization[]) => {
    const next = preferredOrganization(items)
    setOrganizations({ status: 'ready', items })
    if (selectedOrganization.current === next) return
    selectedOrganization.current = next
    setOrganizationId(next)
    setUnitId(null)
    setUnits(next ? { status: 'loading' } : { status: 'ready', items: [] })
    setAccess({ status: next ? 'loading' : 'idle', permissions: [] })
  }, [])

  async function refresh() {
    if (snapshot.status !== 'ready') return
    setOrganizations({ status: 'loading' })
    // Uma nova tentativa também relê o contexto autorizado (efeito abaixo depende de tick).
    setAccess((current) =>
      current.status === 'ready' ? current : { status: 'loading', permissions: [] },
    )
    const listed = await listOrganizations()
    if (!listed.ok) {
      setOrganizations({ status: listed.status === 'expired' ? 'expired' : 'error' })
      return
    }
    const items = Array.isArray(listed.body) ? listed.body.filter(isOrganization) : []
    chooseOrganization(items)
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
      chooseOrganization(items)
    })
    return () => controller.abort()
  }, [snapshot, chooseOrganization])

  useEffect(() => {
    if (!organizationId) return
    window.localStorage.setItem(ORGANIZATION_KEY, organizationId)
    let active = true
    listUnits(organizationId).then((listed) => {
      if (!active) return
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
      if (next) window.localStorage.setItem(UNIT_KEY, next)
    })
    return () => {
      active = false
    }
  }, [organizationId, tick])

  useEffect(() => {
    if (!organizationId) return
    const controller = new AbortController()
    readContext(organizationId, unitId, controller.signal).then((result) => {
      if (controller.signal.aborted) return
      if (!result.ok || result.body.organizationId !== organizationId) {
        setAccess({
          status: result.ok
            ? 'error'
            : result.status === 'expired'
              ? 'expired'
              : result.status === 'denied'
                ? 'denied'
                : 'error',
          permissions: [],
        })
        return
      }
      setAccess({ ...result.body, status: 'ready' })
    })
    return () => controller.abort()
  }, [organizationId, unitId, tick])

  function selectOrganization(id: string) {
    if (id === selectedOrganization.current) return
    selectedOrganization.current = id
    setOrganizationId(id)
    setUnitId(null)
    setUnits({ status: 'loading' })
    setAccess({ status: 'loading', permissions: [] })
    window.localStorage.removeItem(UNIT_KEY)
  }

  function selectUnit(id: string) {
    setUnitId(id)
    setAccess({ status: 'loading', permissions: [] })
    window.localStorage.setItem(UNIT_KEY, id)
  }

  return (
    <BusinessContext.Provider
      value={{
        organizations,
        units,
        access: organizationId ? access : { status: 'idle', permissions: [] },
        organizationId,
        unitId,
        selectOrganization,
        selectUnit,
        refresh,
        can: (permission) => allows(access.permissions, permission),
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
  return typeof value?.id === 'string' && typeof value?.organizationId === 'string'
}
