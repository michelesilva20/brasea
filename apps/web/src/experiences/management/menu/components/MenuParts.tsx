import { Link } from 'react-router'
import { Badge, EmptyState, ErrorState } from '@brasea/ui'
import type { ManagementFailure } from '../../api.ts'
import { formatMoney } from '../../money.ts'
import { formatCost, formatPercent } from '../../costs/cost-format.ts'
import {
  menuFailureMessage,
  type Availability,
  type MenuItemCost,
  type Money,
  type PriceSource,
} from '../menu-api.ts'

/** Preço em reais. O texto vem do servidor; só a formatação é local. */
export function Price({ money }: { money: Money }) {
  return (
    <span className="whitespace-nowrap [font-variant-numeric:tabular-nums]">
      {formatMoney(money.amount, money.currency)}
    </span>
  )
}

export function PriceSourceBadge({ source }: { source: PriceSource }) {
  return source === 'UNIT' ? (
    <Badge tone="brand">preço da unidade</Badge>
  ) : (
    <Badge tone="neutral">preço do catálogo</Badge>
  )
}

export function AvailabilityBadge({
  availability,
  reason,
}: {
  availability: Availability
  reason: string | null
}) {
  if (availability === 'AVAILABLE') return <Badge tone="success">Disponível</Badge>
  return (
    <Badge tone="warning" title={reason ?? undefined}>
      Pausado{reason ? ` · ${reason}` : ''}
    </Badge>
  )
}

/** Custo da porção comparado ao preço efetivo da unidade (ENG-019, com costs.read). */
export function MenuItemCostSummary({ cost }: { cost: MenuItemCost | undefined }) {
  if (!cost) return <span className="text-sm text-fg-muted">—</span>
  switch (cost.status) {
    case 'NO_RECIPE':
      return <span className="text-sm text-fg-muted">Sem ficha publicada</span>
    case 'NOT_PORTIONED':
      return <span className="text-sm text-fg-muted">Rendimento sem porção</span>
    case 'INCOMPLETE':
      return <Badge tone="warning">Incompleto · {cost.missingItems} sem custo</Badge>
    default:
      return (
        <dl className="m-0 grid grid-cols-[auto_auto] gap-x-3 text-sm [font-variant-numeric:tabular-nums]">
          <dt className="text-fg-muted">Porção</dt>
          <dd className="m-0">{cost.costPerPortion ? formatCost(cost.costPerPortion) : '—'}</dd>
          {cost.priceComparison ? (
            <>
              <dt className="text-fg-muted">Custo</dt>
              <dd className="m-0">{formatPercent(cost.priceComparison.costPercent)}</dd>
              <dt className="text-fg-muted">Margem</dt>
              <dd className="m-0">{formatCost(cost.priceComparison.grossMargin)}</dd>
            </>
          ) : null}
        </dl>
      )
  }
}

/** Sem unidade de negócio não há cardápio: ele pertence à unidade. */
export function MenuUnitRequired() {
  return (
    <EmptyState
      title="Selecione uma unidade de negócio"
      description="O cardápio é montado por unidade. Escolha a unidade no seletor do workspace para ver e organizar os itens."
    />
  )
}

/** Estado de erro do cardápio. Revogação e sessão expirada não mantêm dados anteriores. */
export function MenuError({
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
        <p className="m-0 text-sm text-fg-muted">{menuFailureMessage(failure)}</p>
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
      title={
        failure.kind === 'denied' ? 'Acesso ao cardápio indisponível' : 'Cardápio indisponível'
      }
      description={menuFailureMessage(failure)}
      onRetry={failure.kind === 'denied' ? undefined : onRetry}
    />
  )
}
