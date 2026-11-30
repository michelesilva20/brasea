import { Link } from 'react-router'
import { useBusiness } from './BusinessProvider.tsx'

export function BusinessSwitchers() {
  const business = useBusiness()
  if (business.organizations.status === 'loading' || business.organizations.status === 'idle') {
    return <p className="m-0 text-sm text-fg-muted">Carregando organizações</p>
  }
  if (business.organizations.status === 'expired') {
    return <p className="m-0 text-sm text-fg-muted">A sessão expirou.</p>
  }
  if (business.organizations.status === 'error') {
    return <p className="m-0 text-sm text-danger">Não foi possível consultar as organizações.</p>
  }
  if (business.organizations.status !== 'ready') return null
  const organizations = business.organizations.items
  if (organizations.length === 0) {
    return (
      <Link to="/app/onboarding" className="brasea-halo-focus text-sm font-medium text-primary">
        Criar organização
      </Link>
    )
  }
  return (
    <div className="flex w-full min-w-0 flex-wrap items-center gap-3 sm:w-auto">
      <label className="grid min-w-0 max-w-full grid-cols-[auto_minmax(0,1fr)] items-center gap-2 text-sm font-medium text-fg">
        Organização
        <select
          aria-label="Organização"
          className="brasea-halo-focus min-h-11 w-full min-w-0 max-w-full rounded-full border border-border bg-surface px-3 text-sm"
          value={business.organizationId ?? ''}
          onChange={(event) => business.selectOrganization(event.target.value)}
        >
          {organizations.map((item) => (
            <option key={item.id} value={item.id}>
              {item.displayName}
            </option>
          ))}
        </select>
      </label>
      <label className="grid min-w-0 max-w-full grid-cols-[auto_minmax(0,1fr)] items-center gap-2 text-sm font-medium text-fg">
        Unidade
        <select
          aria-label="Unidade"
          className="brasea-halo-focus min-h-11 w-full min-w-0 max-w-full rounded-full border border-border bg-surface px-3 text-sm"
          value={business.unitId ?? ''}
          onChange={(event) => business.selectUnit(event.target.value)}
          disabled={
            business.units.status !== 'ready' ||
            (business.units.status === 'ready' && business.units.items.length === 0)
          }
        >
          {business.units.status === 'ready'
            ? business.units.items.map((item) => (
                <option key={item.id} value={item.id}>
                  {item.displayName}
                </option>
              ))
            : null}
        </select>
      </label>
    </div>
  )
}
