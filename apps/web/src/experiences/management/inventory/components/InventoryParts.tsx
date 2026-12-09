import { Link } from 'react-router'
import { Badge, EmptyState, ErrorState } from '@brasea/ui'
import type { ManagementFailure } from '../../api.ts'
import { unitLabel, unitSymbol, type MeasurementUnit } from '../../ingredients/measurement.ts'
import { formatDecimal, formatDelta } from '../decimal.ts'
import { inventoryFailureMessage, MOVEMENT_TYPES, type MovementType } from '../inventory-api.ts'

export function MovementTypeBadge({ type }: { type: MovementType }) {
  return <Badge tone={MOVEMENT_TYPES[type].tone}>{MOVEMENT_TYPES[type].label}</Badge>
}

/** Quantidade com unidade: "2,5 kg". O texto vem do servidor; só a formatação é local. */
export function Quantity({
  value,
  unit,
  signed = false,
  className,
}: {
  value: string
  unit: MeasurementUnit
  signed?: boolean
  className?: string
}) {
  return (
    <span
      className={className ?? 'whitespace-nowrap [font-variant-numeric:tabular-nums]'}
      title={unitLabel(unit)}
    >
      {signed ? formatDelta(value) : formatDecimal(value)}{' '}
      <span className="font-mono text-xs font-semibold">{unitSymbol(unit)}</span>
    </span>
  )
}

export function formatMoment(value: string | null) {
  if (!value) return '—'
  return new Intl.DateTimeFormat('pt-BR', { dateStyle: 'short', timeStyle: 'short' }).format(
    new Date(value),
  )
}

/** Sem unidade de negócio não há saldo para mostrar: o estoque pertence à unidade. */
export function UnitRequired() {
  return (
    <EmptyState
      title="Selecione uma unidade de negócio"
      description="O estoque é controlado por unidade. Escolha a unidade no seletor do workspace para ver saldos e movimentações."
    />
  )
}

/** Estado de erro do estoque. Revogação e sessão expirada não mantêm dados anteriores. */
export function InventoryError({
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
        <p className="m-0 text-sm text-fg-muted">{inventoryFailureMessage(failure)}</p>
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
      title={failure.kind === 'denied' ? 'Acesso ao estoque indisponível' : 'Estoque indisponível'}
      description={inventoryFailureMessage(failure)}
      onRetry={failure.kind === 'denied' ? undefined : onRetry}
    />
  )
}
