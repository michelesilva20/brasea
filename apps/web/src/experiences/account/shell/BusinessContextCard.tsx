import { Link } from 'react-router'
import { ChevronsUpDown, Store } from 'lucide-react'
import { cn } from '@brasea/ui'
import { useBusiness } from '../../organization/BusinessProvider.tsx'

const selectClass =
  'min-h-6 w-full min-w-0 cursor-pointer appearance-none truncate border-0 bg-transparent p-0 pr-6 outline-none disabled:cursor-default'

/**
 * Seletor de organização e unidade no cartão aprovado da sidebar. Os dados vêm do Identity;
 * a escolha fica em `brasea.organization` e `brasea.unit` e o servidor valida de novo.
 */
export function BusinessContextCard({
  collapsed = false,
  onExpand,
}: {
  collapsed?: boolean
  onExpand?: () => void
}) {
  const business = useBusiness()
  const status = business.organizations.status
  const organizations = status === 'ready' ? business.organizations.items : []
  const units = business.units.status === 'ready' ? business.units.items : []
  const organization = organizations.find((item) => item.id === business.organizationId)
  const unit = units.find((item) => item.id === business.unitId)

  const icon = (
    <span
      aria-hidden="true"
      className="grid size-10 shrink-0 place-items-center rounded-cards bg-primary/10 text-primary"
    >
      <Store size={20} strokeWidth={1.75} />
    </span>
  )

  if (collapsed) {
    return (
      <button
        type="button"
        onClick={onExpand}
        title={organization ? `${organization.displayName} · ${unit?.displayName ?? ''}` : ''}
        className="ws-card ws-lift brasea-halo-focus flex w-full items-center justify-center p-2"
      >
        <span className="sr-only">
          {organization
            ? `Trocar organização ou unidade. Atual: ${organization.displayName}${unit ? `, ${unit.displayName}` : ''}.`
            : 'Abrir contexto da organização.'}
        </span>
        {icon}
      </button>
    )
  }

  let body
  if (status === 'idle' || status === 'loading') {
    body = (
      <p role="status" className="m-0 text-sm text-fg-muted">
        Carregando organizações
      </p>
    )
  } else if (status === 'expired') {
    body = <p className="m-0 text-sm text-fg-muted">A sessão expirou.</p>
  } else if (status === 'error') {
    body = <p className="m-0 text-sm text-danger">Não foi possível consultar as organizações.</p>
  } else if (organizations.length === 0) {
    body = (
      <Link to="/app/onboarding" className="brasea-halo-focus text-sm font-medium text-primary">
        Criar organização
      </Link>
    )
  } else {
    const noUnits = business.units.status !== 'ready' || units.length === 0
    body = (
      <span className="relative flex min-w-0 flex-1 flex-col leading-tight">
        <select
          aria-label="Organização"
          className={cn(selectClass, 'text-[0.875rem] font-semibold text-fg')}
          value={business.organizationId ?? ''}
          onChange={(event) => business.selectOrganization(event.target.value)}
        >
          {organizations.map((item) => (
            <option key={item.id} value={item.id}>
              {item.displayName}
            </option>
          ))}
        </select>
        <span className="flex min-w-0 items-center gap-1.5 text-xs text-fg-muted">
          <span
            aria-hidden="true"
            className={cn('size-1.5 shrink-0 rounded-full', unit ? 'bg-success' : 'bg-line')}
          />
          <select
            aria-label="Unidade"
            className={cn(selectClass, 'text-xs text-fg-muted')}
            value={business.unitId ?? ''}
            onChange={(event) => business.selectUnit(event.target.value)}
            disabled={noUnits}
          >
            {noUnits ? <option value="">Nenhuma unidade</option> : null}
            {units.map((item) => (
              <option key={item.id} value={item.id}>
                {item.displayName}
              </option>
            ))}
          </select>
        </span>
        <ChevronsUpDown
          aria-hidden="true"
          size={16}
          className="pointer-events-none absolute top-1/2 right-0 -translate-y-1/2 text-fg-muted"
        />
      </span>
    )
  }

  return (
    <div className="ws-card flex w-full items-center gap-3 p-3 focus-within:ring-2 focus-within:ring-primary/40">
      {icon}
      {body}
    </div>
  )
}
