import { useState } from 'react'
import { Badge, Modal, Pagination, Skeleton } from '@brasea/ui'
import type { ManagementScope } from '../../api.ts'
import { formatWhen } from '../../recipes/components/RecipeParts.tsx'
import { scopeKey, useRemote } from '../../useCatalog.ts'
import { listCostEntries, type IngredientCost } from '../costs-api.ts'
import { CostError, CostReference } from './CostParts.tsx'

/** Histórico imutável: o registro de maior número é o custo atual. */
export function CostHistoryModal({
  scope,
  ingredient,
  onClose,
}: {
  scope: ManagementScope
  ingredient: IngredientCost
  onClose: () => void
}) {
  const [page, setPage] = useState(0)
  const entries = useRemote(
    scopeKey(scope, 'cost-entries', ingredient.ingredientId, page),
    (signal) => listCostEntries(scope, ingredient.ingredientId, page, signal),
  )
  const state = entries.state
  return (
    <Modal
      open
      onClose={onClose}
      title={`Histórico de custo de ${ingredient.ingredientName}`}
      description="Registros não são editados nem excluídos. Vale o mais recente."
    >
      {state.status === 'failed' ? (
        <CostError failure={state.failure} onRetry={entries.reload} />
      ) : state.status !== 'ready' ? (
        <Skeleton className="h-24 w-full" />
      ) : state.data.items.length === 0 ? (
        <p className="m-0 text-sm text-fg-muted">Nenhum custo registrado ainda.</p>
      ) : (
        <div className="grid gap-4">
          <ol className="m-0 grid list-none gap-2 p-0" aria-label="Custos registrados">
            {state.data.items.map((entry, index) => (
              <li
                key={entry.number}
                className="flex flex-wrap items-center justify-between gap-2 rounded-panels border border-line px-4 py-3"
              >
                <span className="flex flex-wrap items-center gap-2 font-medium">
                  <CostReference entry={entry} />
                  {page === 0 && index === 0 ? <Badge tone="success">Atual</Badge> : null}
                </span>
                <span className="text-sm text-fg-muted">{formatWhen(entry.recordedAt)}</span>
              </li>
            ))}
          </ol>
          {state.data.totalPages > 1 ? (
            <Pagination
              page={page + 1}
              pages={state.data.totalPages}
              onPage={(next) => setPage(next - 1)}
            />
          ) : null}
        </div>
      )}
    </Modal>
  )
}
