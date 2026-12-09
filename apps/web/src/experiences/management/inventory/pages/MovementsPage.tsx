import { useMemo, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { Undo2, X } from 'lucide-react'
import {
  Badge,
  Breadcrumb,
  Button,
  DataTable,
  EmptyState,
  FilterBar,
  Input,
  MotionReveal,
  PageContainer,
  PageHeader,
  Pagination,
  Select,
  Skeleton,
  useToast,
  type DataColumn,
} from '@brasea/ui'
import { ManagementSections } from '../../components/ManagementNav.tsx'
import { scopeKey, useRemote } from '../../useCatalog.ts'
import { isZeroQuantity } from '../decimal.ts'
import {
  listBalances,
  listMovements,
  MOVEMENT_TYPES,
  type MovementType,
  type StockMovement,
} from '../inventory-api.ts'
import { useInventoryScope } from '../useInventoryScope.ts'
import { ReverseMovementModal } from '../components/ReverseMovementModal.tsx'
import {
  formatMoment,
  InventoryError,
  MovementTypeBadge,
  Quantity,
  UnitRequired,
} from '../components/InventoryParts.tsx'

const PAGE_SIZE = 20
const TYPES = Object.keys(MOVEMENT_TYPES) as MovementType[]

/** Meia-noite local do dia informado (yyyy-mm-dd) em ISO-8601; `nextDay` dá o fim exclusivo. */
function dayBoundary(day: string, nextDay: boolean) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(day)) return ''
  const [year, month, date] = day.split('-').map((part) => Number.parseInt(part, 10))
  const moment = new Date(year!, month! - 1, date! + (nextDay ? 1 : 0))
  return Number.isNaN(moment.getTime()) ? '' : moment.toISOString()
}

/**
 * Histórico de movimentações da unidade (ENG-016, MGT-006), da mais recente para a mais
 * antiga. O livro é imutável: o único ajuste posterior é o estorno, que cria outro registro.
 */
export function MovementsPage() {
  const { scope, missingUnit, unitName, canManage } = useInventoryScope()
  const toast = useToast()
  const [params, setParams] = useSearchParams()
  const ingredientId = params.get('ingredientId') ?? ''
  const [type, setType] = useState<MovementType | ''>('')
  const [fromDay, setFromDay] = useState('')
  const [toDay, setToDay] = useState('')
  const [page, setPage] = useState(0)
  const [reversing, setReversing] = useState<StockMovement | null>(null)
  const [version, setVersion] = useState(0)
  const from = dayBoundary(fromDay, false)
  const to = dayBoundary(toDay, true)
  const invalidPeriod = Boolean(from && to && from >= to)

  const query = useMemo(
    () => ({ page, size: PAGE_SIZE, ingredientId, type, from, to }),
    [page, ingredientId, type, from, to],
  )
  const movements = useRemote(
    invalidPeriod ? null : scopeKey(scope, 'movements', JSON.stringify(query), version),
    (signal) => listMovements(scope!, query, signal),
  )
  const ingredients = useRemote(scopeKey(scope, 'movement-ingredients'), (signal) =>
    listBalances(
      scope!,
      {
        page: 0,
        size: 100,
        search: '',
        categoryId: '',
        dimension: '',
        ingredientStatus: 'ALL',
        stock: 'ALL',
        sort: 'name,asc',
      },
      signal,
    ),
  )
  const ingredientItems = ingredients.state.status === 'ready' ? ingredients.state.data.items : []
  const dirty = Boolean(ingredientId || type || fromDay || toDay)

  function setIngredient(value: string) {
    const next = new URLSearchParams(params)
    if (value) next.set('ingredientId', value)
    else next.delete('ingredientId')
    setParams(next, { replace: true })
    setPage(0)
  }

  function clearFilters() {
    setIngredient('')
    setType('')
    setFromDay('')
    setToDay('')
    setPage(0)
  }

  const reversible = (movement: StockMovement) =>
    canManage &&
    movement.type !== 'REVERSAL' &&
    movement.reversedByMovementId === null &&
    !isZeroQuantity(movement.delta.replace(/^-/, ''))

  const columns: DataColumn<StockMovement>[] = [
    {
      key: 'createdAt',
      header: 'Registrada em',
      cell: (movement) => (
        <span className="whitespace-nowrap">{formatMoment(movement.createdAt)}</span>
      ),
    },
    {
      key: 'ingredient',
      header: 'Ingrediente',
      cell: (movement) => <span className="font-medium">{movement.ingredientName}</span>,
    },
    {
      key: 'type',
      header: 'Tipo',
      cell: (movement) => (
        <div className="flex flex-wrap items-center gap-2">
          <MovementTypeBadge type={movement.type} />
          {movement.reversedByMovementId ? <Badge tone="neutral">Estornada</Badge> : null}
        </div>
      ),
    },
    {
      key: 'quantity',
      header: 'Informado',
      cell: (movement) => <Quantity value={movement.quantity} unit={movement.unit} />,
    },
    {
      key: 'delta',
      header: 'Efeito no saldo',
      cell: (movement) => <Quantity value={movement.delta} unit={movement.canonicalUnit} signed />,
    },
    {
      key: 'balance',
      header: 'Saldo após',
      cell: (movement) => <Quantity value={movement.balanceAfter} unit={movement.canonicalUnit} />,
    },
    {
      key: 'reason',
      header: 'Motivo',
      cell: (movement) => (
        <span className="line-clamp-2 min-w-[8rem] text-sm">{movement.reason ?? '—'}</span>
      ),
    },
    ...(canManage
      ? [
          {
            key: 'actions',
            header: 'Ações',
            cell: (movement: StockMovement) =>
              reversible(movement) ? (
                <Button
                  variant="ghost"
                  leftIcon={<Undo2 aria-hidden="true" size={16} />}
                  onClick={() => setReversing(movement)}
                  aria-label={`Estornar ${MOVEMENT_TYPES[movement.type].label.toLocaleLowerCase('pt-BR')} de ${movement.ingredientName}`}
                >
                  Estornar
                </Button>
              ) : null,
          },
        ]
      : []),
  ]

  const state = movements.state
  const data = state.status === 'ready' ? state.data : null
  const shown =
    state.status === 'ready'
      ? state.data.items
      : state.status === 'loading'
        ? (state.previous?.items ?? null)
        : null
  const label = (total: number) => (total === 1 ? 'movimentação' : 'movimentações')

  return (
    <main className="px-4 pt-6 pb-16 sm:px-8">
      <PageContainer>
        <Breadcrumb
          items={[
            { label: 'Workspace' },
            { label: 'Management' },
            { label: 'Estoque' },
            { label: 'Movimentações', current: true },
          ]}
        />
        <PageHeader
          eyebrow={`Management · Estoque${unitName ? ` · ${unitName}` : ''}`}
          title="Movimentações"
          description="Histórico da unidade, do registro mais recente ao mais antigo. Nada é editado ou apagado: o estorno cria um novo registro com o efeito oposto."
          actions={
            <Link
              to="/app/management/inventory"
              className="brasea-halo-focus inline-flex min-h-11 items-center rounded-full px-3 text-sm font-medium text-primary"
            >
              Ver saldos
            </Link>
          }
        />
        <ManagementSections />
        {missingUnit ? (
          <section className="brasea-card p-5">
            <UnitRequired />
          </section>
        ) : (
          <>
            <FilterBar label="Filtros de movimentações">
              <div className="grid w-full gap-3 sm:grid-cols-2 xl:grid-cols-4">
                <Select
                  label="Ingrediente"
                  value={ingredientId}
                  onChange={(event) => setIngredient(event.target.value)}
                >
                  <option value="">Todos</option>
                  {ingredientItems.map((item) => (
                    <option key={item.ingredientId} value={item.ingredientId}>
                      {item.ingredientName}
                    </option>
                  ))}
                </Select>
                <Select
                  label="Tipo"
                  value={type}
                  onChange={(event) => {
                    setType(event.target.value as MovementType | '')
                    setPage(0)
                  }}
                >
                  <option value="">Todos</option>
                  {TYPES.map((value) => (
                    <option key={value} value={value}>
                      {MOVEMENT_TYPES[value].label}
                    </option>
                  ))}
                </Select>
                <Input
                  label="De"
                  type="date"
                  value={fromDay}
                  onChange={(event) => {
                    setFromDay(event.target.value)
                    setPage(0)
                  }}
                />
                <Input
                  label="Até"
                  type="date"
                  value={toDay}
                  errorMessage={invalidPeriod ? 'O fim precisa ser depois do início.' : undefined}
                  onChange={(event) => {
                    setToDay(event.target.value)
                    setPage(0)
                  }}
                />
                {dirty ? (
                  <div className="flex items-center sm:col-span-2 xl:col-span-4">
                    <Button
                      variant="ghost"
                      leftIcon={<X aria-hidden="true" size={16} />}
                      onClick={clearFilters}
                    >
                      Limpar filtros
                    </Button>
                  </div>
                ) : null}
              </div>
            </FilterBar>
            <section
              aria-label="Movimentações da unidade"
              aria-busy={state.status === 'loading'}
              className="brasea-card p-3 sm:p-5"
            >
              {state.status === 'failed' ? (
                <InventoryError failure={state.failure} onRetry={movements.reload} />
              ) : invalidPeriod ? (
                <EmptyState
                  title="Período inválido"
                  description="Escolha uma data final igual ou posterior à inicial."
                />
              ) : shown === null ? (
                <div aria-label="Carregando movimentações" className="grid gap-3">
                  <Skeleton className="h-10 w-full" />
                  <Skeleton className="h-10 w-full" />
                  <Skeleton className="h-10 w-full" />
                </div>
              ) : shown.length === 0 ? (
                <EmptyState
                  title={dirty ? 'Nenhuma movimentação nos filtros' : 'Nenhuma movimentação ainda'}
                  description={
                    dirty
                      ? 'Ajuste os filtros ou limpe-os para ver todo o histórico.'
                      : 'Entradas, ajustes, perdas e contagens desta unidade aparecem aqui.'
                  }
                  action={
                    dirty ? (
                      <Button variant="outline" onClick={clearFilters}>
                        Limpar filtros
                      </Button>
                    ) : undefined
                  }
                />
              ) : (
                <MotionReveal key="table">
                  <DataTable
                    caption="Movimentações de estoque da unidade"
                    columns={columns}
                    rows={shown}
                    getRowKey={(row) => row.id}
                  />
                </MotionReveal>
              )}
              {data && data.totalPages > 1 ? (
                <div className="mt-4 flex flex-wrap items-center justify-between gap-3">
                  <p className="m-0 text-sm text-fg-muted">
                    {data.totalElements} {label(data.totalElements)}
                  </p>
                  <Pagination
                    page={data.page + 1}
                    pages={data.totalPages}
                    onPage={(next) => setPage(next - 1)}
                  />
                </div>
              ) : data ? (
                <p className="m-0 mt-4 text-sm text-fg-muted">
                  {data.totalElements} {label(data.totalElements)}
                </p>
              ) : null}
            </section>
          </>
        )}
      </PageContainer>
      {reversing && scope ? (
        <ReverseMovementModal
          scope={scope}
          movement={reversing}
          onClose={() => setReversing(null)}
          onReversed={(reversal) => {
            setReversing(null)
            toast.push({
              variant: 'success',
              title: 'Movimentação estornada',
              description: `${reversal.ingredientName}: saldo atualizado.`,
            })
            setVersion((value) => value + 1)
          }}
        />
      ) : null}
    </main>
  )
}
