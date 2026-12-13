import { Link, NavLink } from 'react-router'
import { Badge, ErrorState, cn } from '@brasea/ui'
import type { ManagementFailure } from '../../api.ts'
import { unitSymbol } from '../../ingredients/measurement.ts'
import { formatDecimal } from '../../inventory/decimal.ts'
import { yieldLabel } from '../../recipes/recipe-form.ts'
import type { YieldUnit } from '../../recipes/recipes-api.ts'
import { costFailureMessage, type CostCoverage, type CostEntry } from '../costs-api.ts'
import { formatCost } from '../cost-format.ts'

/** Valor em reais. O texto vem do servidor; só a formatação é local. */
export function Money({ value, className }: { value: string; className?: string }) {
  return (
    <span className={cn('whitespace-nowrap [font-variant-numeric:tabular-nums]', className)}>
      {formatCost(value)}
    </span>
  )
}

/** Rendimento no singular: "porção", "un", "kg". */
export function yieldUnitLabel(unit: YieldUnit) {
  return unit === 'PORTION' ? 'porção' : yieldLabel(unit)
}

/** "R$ 28,90 por 5 kg". */
export function CostReference({ entry }: { entry: CostEntry }) {
  return (
    <span className="whitespace-nowrap [font-variant-numeric:tabular-nums]">
      {formatCost(entry.amount)} por {formatDecimal(entry.quantity)} {unitSymbol(entry.unit)}
    </span>
  )
}

export function CoverageBadge({ coverage, missing }: { coverage: CostCoverage; missing: number }) {
  if (coverage === 'COMPLETE') return <Badge tone="success">Completo</Badge>
  if (coverage === 'EMPTY') return <Badge tone="neutral">Sem itens</Badge>
  return <Badge tone="warning">Incompleto · {missing} sem custo</Badge>
}

/** Alterna entre o custo dos ingredientes e o das fichas. */
export function CostTabs() {
  const item = ({ isActive }: { isActive: boolean }) =>
    cn(
      'brasea-halo-focus inline-flex min-h-10 items-center border-b-2 px-1 text-sm font-medium',
      isActive ? 'border-primary text-primary' : 'border-transparent text-fg-muted hover:text-fg',
    )
  return (
    <nav aria-label="Custos" className="flex flex-wrap gap-6 border-b border-line">
      <NavLink to="/app/management/costs" end className={item}>
        Ingredientes
      </NavLink>
      <NavLink to="/app/management/costs/recipes" className={item}>
        Receitas
      </NavLink>
    </nav>
  )
}

export function CostError({
  failure,
  onRetry,
}: {
  failure: ManagementFailure
  onRetry: () => void
}) {
  if (failure.kind === 'expired') {
    return (
      <div className="flex flex-col items-center gap-3 py-8 text-center" role="alert">
        <p className="m-0 font-semibold">Sessão expirada</p>
        <p className="m-0 text-sm text-fg-muted">{costFailureMessage(failure)}</p>
        <Link
          className="brasea-halo-focus rounded-full text-sm font-medium text-primary"
          to="/login"
        >
          Entrar de novo
        </Link>
      </div>
    )
  }
  return (
    <ErrorState
      title={failure.kind === 'denied' ? 'Acesso aos custos indisponível' : 'Custos indisponíveis'}
      description={costFailureMessage(failure)}
      onRetry={failure.kind === 'denied' || failure.kind === 'not-found' ? undefined : onRetry}
    />
  )
}
