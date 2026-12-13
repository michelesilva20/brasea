import { useState } from 'react'
import { SectionCard, SegmentedControl, Skeleton } from '@brasea/ui'
import type { ManagementScope } from '../../api.ts'
import { unitSymbol } from '../../ingredients/measurement.ts'
import { formatDecimal } from '../../inventory/decimal.ts'
import { scopeKey, useRemote } from '../../useCatalog.ts'
import { getRecipeCost, type RecipeCost, type RecipeCostContent } from '../costs-api.ts'
import { formatPercent } from '../cost-format.ts'
import { CostError, CostReference, CoverageBadge, Money, yieldUnitLabel } from './CostParts.tsx'

/**
 * Custo da ficha (ENG-018), só com costs.read. Calculado no servidor com os custos atuais
 * dos ingredientes. O rascunho considera o que está salvo, não o que está sendo digitado.
 */
export function RecipeCostPanel({
  scope,
  recipeId,
  recipeVersion,
  published,
}: {
  scope: ManagementScope | null
  recipeId: string
  recipeVersion: number
  published: boolean
}) {
  const [choice, setChoice] = useState<RecipeCostContent>('PUBLISHED')
  const content = published ? choice : 'DRAFT'
  const cost = useRemote(
    scopeKey(scope, 'recipe-cost', recipeId, recipeVersion, content),
    (signal) => getRecipeCost(scope!, recipeId, content, signal),
  )
  const state = cost.state
  return (
    <SectionCard title="Custo">
      {published ? (
        <div className="w-fit max-w-full">
          <SegmentedControl<RecipeCostContent>
            label="Conteúdo"
            value={choice}
            onChange={setChoice}
            options={[
              { value: 'PUBLISHED', label: 'Versão publicada' },
              { value: 'DRAFT', label: 'Rascunho salvo' },
            ]}
          />
        </div>
      ) : (
        <p className="m-0 text-sm text-fg-muted">Custo do rascunho salvo.</p>
      )}
      {state.status === 'failed' ? (
        <CostError failure={state.failure} onRetry={cost.reload} />
      ) : state.status !== 'ready' ? (
        <div aria-label="Carregando custo">
          <Skeleton className="h-24 w-full" />
        </div>
      ) : (
        <CostSheet cost={state.data} />
      )}
    </SectionCard>
  )
}

function CostSheet({ cost }: { cost: RecipeCost }) {
  if (cost.coverage === 'EMPTY') {
    return <p className="m-0 text-sm text-fg-muted">Sem ingredientes para custear.</p>
  }
  return (
    <div className="grid gap-4">
      <div className="flex flex-wrap items-center gap-3">
        <CoverageBadge coverage={cost.coverage} missing={cost.missingItems} />
        {cost.coverage === 'INCOMPLETE' ? (
          <p className="m-0 text-sm text-fg-muted">
            O total aparece quando todos os ingredientes tiverem custo.
          </p>
        ) : null}
      </div>
      {cost.total !== null ? (
        <dl className="m-0 grid gap-4 text-sm sm:grid-cols-2 xl:grid-cols-4">
          <Figure label="Custo total">
            <Money value={cost.total} />
          </Figure>
          {cost.costPerYieldUnit !== null && cost.yield ? (
            <Figure label={`Custo por ${yieldUnitLabel(cost.yield.unit)}`}>
              <Money value={cost.costPerYieldUnit} />
            </Figure>
          ) : null}
          {cost.priceComparison ? (
            <>
              <Figure label="Custo sobre o preço">
                {formatPercent(cost.priceComparison.costPercent)}
              </Figure>
              <Figure label="Margem bruta">
                <Money value={cost.priceComparison.grossMargin} />
              </Figure>
            </>
          ) : null}
        </dl>
      ) : null}
      <ul className="m-0 grid list-none gap-2 p-0" aria-label="Custo por ingrediente">
        {cost.items.map((item) => (
          <li
            key={item.ingredientId}
            className="flex flex-wrap items-center justify-between gap-2 border-t border-line pt-2 text-sm"
          >
            <span>
              <span className="font-medium">{item.ingredientName}</span>{' '}
              <span className="text-fg-muted">
                {formatDecimal(item.quantity)} {unitSymbol(item.unit)}
                {item.ingredientStatus === 'ARCHIVED' ? ' · arquivado' : ''}
              </span>
            </span>
            {item.cost !== null && item.reference ? (
              <span className="text-right">
                <Money value={item.cost} className="font-medium" />{' '}
                <span className="text-fg-muted">
                  (<CostReference entry={item.reference} />)
                </span>
              </span>
            ) : (
              <span className="font-medium text-warning">Sem custo</span>
            )}
          </li>
        ))}
      </ul>
      <p className="m-0 text-xs text-fg-muted">
        Só ingredientes, com os custos atuais. Mão de obra, energia, embalagem e impostos não
        entram.
      </p>
    </div>
  )
}

function Figure({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div>
      <dt className="text-fg-muted">{label}</dt>
      <dd className="m-0 text-lg font-semibold">{children}</dd>
    </div>
  )
}
