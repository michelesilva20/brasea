import { useEffect, useMemo, useState } from 'react'
import { BookOpenCheck, CircleDollarSign, CircleHelp, History, Plus, X } from 'lucide-react'
import {
  Breadcrumb,
  Button,
  DataTable,
  EmptyState,
  FilterBar,
  MetricCard,
  MotionReveal,
  PageContainer,
  PageHeader,
  Pagination,
  SearchInput,
  Select,
  Skeleton,
  useToast,
  type DataColumn,
} from '@brasea/ui'
import type { StatusFilter } from '../../api.ts'
import { CatalogStatusBadge } from '../../components/CatalogParts.tsx'
import { ManagementSections } from '../../components/ManagementNav.tsx'
import { unitSymbol } from '../../ingredients/measurement.ts'
import { formatWhen } from '../../recipes/components/RecipeParts.tsx'
import { scopeKey, useManagementScope, useRemote } from '../../useCatalog.ts'
import { CostFormModal } from '../components/CostFormModal.tsx'
import { CostHistoryModal } from '../components/CostHistoryModal.tsx'
import { CostError, CostReference, CostTabs, Money } from '../components/CostParts.tsx'
import {
  listIngredientCosts,
  readCostSummary,
  type CostPresence,
  type IngredientCost,
  type IngredientCostSort,
} from '../costs-api.ts'

const PAGE_SIZE = 12

const SORTS: ReadonlyArray<{ value: IngredientCostSort; label: string }> = [
  { value: 'name,asc', label: 'Nome (A–Z)' },
  { value: 'name,desc', label: 'Nome (Z–A)' },
  { value: 'recordedAt,desc', label: 'Custo mais recente' },
  { value: 'recordedAt,asc', label: 'Custo mais antigo' },
]

/**
 * Custo dos ingredientes (ENG-018). Valor pago por uma quantidade, informado à mão pelo
 * proprietário. Indicadores, busca e histórico vêm da API real.
 */
export function IngredientCostsPage() {
  const { scope, canManage } = useManagementScope('costs.read', 'costs.manage')
  const toast = useToast()
  const [searchInput, setSearchInput] = useState('')
  const [search, setSearch] = useState('')
  const [status, setStatus] = useState<StatusFilter>('ACTIVE')
  const [cost, setCost] = useState<CostPresence>('ALL')
  const [sort, setSort] = useState<IngredientCostSort>('name,asc')
  const [page, setPage] = useState(0)
  const [version, setVersion] = useState(0)
  const [recording, setRecording] = useState<IngredientCost | null>(null)
  const [history, setHistory] = useState<IngredientCost | null>(null)

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setSearch(searchInput.trim())
      setPage(0)
    }, 300)
    return () => window.clearTimeout(timer)
  }, [searchInput])

  const query = useMemo(
    () => ({ page, size: PAGE_SIZE, search, status, cost, sort }),
    [page, search, status, cost, sort],
  )
  const costs = useRemote(
    scopeKey(scope, 'ingredient-costs', JSON.stringify(query), version),
    (signal) => listIngredientCosts(scope!, query, signal),
  )
  const summary = useRemote(scopeKey(scope, 'cost-summary', version), (signal) =>
    readCostSummary(scope!, signal),
  )
  const dirty = Boolean(searchInput || status !== 'ACTIVE' || cost !== 'ALL' || sort !== 'name,asc')

  function clearFilters() {
    setSearchInput('')
    setSearch('')
    setStatus('ACTIVE')
    setCost('ALL')
    setSort('name,asc')
    setPage(0)
  }

  const columns: DataColumn<IngredientCost>[] = [
    {
      key: 'name',
      header: 'Ingrediente',
      cell: (row) => (
        <div className="min-w-[10rem]">
          <span className="font-medium">{row.ingredientName}</span>
          {row.ingredientCode ? (
            <p className="m-0 font-mono text-xs text-fg-muted">{row.ingredientCode}</p>
          ) : null}
        </div>
      ),
    },
    {
      key: 'current',
      header: 'Custo informado',
      cell: (row) =>
        row.currentCost ? (
          <CostReference entry={row.currentCost} />
        ) : (
          <span className="font-medium text-warning">Sem custo</span>
        ),
    },
    {
      key: 'base',
      header: 'Por unidade base',
      cell: (row) =>
        row.costPerBaseUnit !== null ? (
          <span className="whitespace-nowrap">
            <Money value={row.costPerBaseUnit} /> / {unitSymbol(row.baseUnit)}
          </span>
        ) : (
          '—'
        ),
    },
    {
      key: 'recorded',
      header: 'Registrado em',
      cell: (row) => formatWhen(row.currentCost?.recordedAt ?? null),
    },
    {
      key: 'status',
      header: 'Status',
      cell: (row) => <CatalogStatusBadge status={row.ingredientStatus} />,
    },
    {
      key: 'actions',
      header: 'Ações',
      cell: (row) => (
        <div className="flex flex-wrap gap-2">
          {canManage && row.ingredientStatus === 'ACTIVE' ? (
            <Button
              variant="secondary"
              leftIcon={<Plus aria-hidden="true" size={16} />}
              aria-label={`Registrar custo de ${row.ingredientName}`}
              onClick={() => setRecording(row)}
            >
              Registrar
            </Button>
          ) : null}
          {row.currentCost ? (
            <Button
              variant="ghost"
              leftIcon={<History aria-hidden="true" size={16} />}
              aria-label={`Histórico de custo de ${row.ingredientName}`}
              onClick={() => setHistory(row)}
            >
              Histórico
            </Button>
          ) : null}
        </div>
      ),
    },
  ]

  const state = costs.state
  const data = state.status === 'ready' ? state.data : null
  const shown =
    state.status === 'ready'
      ? state.data.items
      : state.status === 'loading'
        ? (state.previous?.items ?? null)
        : null
  const totals = summary.state.status === 'ready' ? summary.state.data : null
  const metric = (value: number | undefined) => ({
    value: totals && value !== undefined ? String(value) : undefined,
    loading: !totals && summary.state.status !== 'failed',
    error: summary.state.status === 'failed' ? 'Indisponível' : undefined,
  })

  return (
    <main className="px-4 pt-6 pb-16 sm:px-8">
      <PageContainer>
        <Breadcrumb
          items={[
            { label: 'Workspace' },
            { label: 'Management' },
            { label: 'Custos', current: true },
          ]}
        />
        <PageHeader
          eyebrow="Management · Custos"
          title="Custo dos ingredientes"
          description="Quanto você paga por cada ingrediente. O custo mais recente vale para todas as receitas."
        />
        <ManagementSections />
        <CostTabs />
        {!canManage ? (
          <p className="m-0 text-sm text-fg-muted" role="note">
            Consulta somente leitura. Registrar custos exige a permissão costs.manage.
          </p>
        ) : null}
        <section
          aria-label="Indicadores de custo"
          className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4"
        >
          <MetricCard
            icon={<CircleDollarSign size={18} />}
            label="Ingredientes com custo"
            {...metric(totals?.withCost)}
          />
          <MetricCard
            icon={<CircleHelp size={18} />}
            label="Ingredientes sem custo"
            {...metric(totals?.withoutCost)}
          />
          <MetricCard
            icon={<BookOpenCheck size={18} />}
            label="Receitas com custo completo"
            {...metric(totals?.completeRecipes)}
          />
          <MetricCard
            icon={<CircleHelp size={18} />}
            label="Receitas incompletas"
            {...metric(totals?.incompleteRecipes)}
          />
        </section>
        <FilterBar label="Filtros de custo">
          <div className="grid w-full gap-3 sm:grid-cols-2 xl:grid-cols-[minmax(14rem,1.6fr)_repeat(3,minmax(9rem,1fr))_auto]">
            <SearchInput
              label="Buscar por nome ou código"
              value={searchInput}
              maxLength={100}
              onChange={(event) => setSearchInput(event.target.value)}
            />
            <Select
              label="Custo"
              value={cost}
              onChange={(event) => {
                setCost(event.target.value as CostPresence)
                setPage(0)
              }}
            >
              <option value="ALL">Com ou sem custo</option>
              <option value="WITH">Com custo</option>
              <option value="WITHOUT">Sem custo</option>
            </Select>
            <Select
              label="Status"
              value={status}
              onChange={(event) => {
                setStatus(event.target.value as StatusFilter)
                setPage(0)
              }}
            >
              <option value="ACTIVE">Ativos</option>
              <option value="ARCHIVED">Arquivados</option>
              <option value="ALL">Todos</option>
            </Select>
            <Select
              label="Ordenar por"
              value={sort}
              onChange={(event) => {
                setSort(event.target.value as IngredientCostSort)
                setPage(0)
              }}
            >
              {SORTS.map((option) => (
                <option key={option.value} value={option.value}>
                  {option.label}
                </option>
              ))}
            </Select>
            {dirty ? (
              <Button
                variant="ghost"
                className="self-end"
                leftIcon={<X aria-hidden="true" size={16} />}
                onClick={clearFilters}
              >
                Limpar filtros
              </Button>
            ) : null}
          </div>
        </FilterBar>
        <section
          aria-label="Custo dos ingredientes"
          aria-busy={state.status === 'loading'}
          className="brasea-card p-3 sm:p-5"
        >
          {state.status === 'failed' ? (
            <CostError failure={state.failure} onRetry={costs.reload} />
          ) : shown === null ? (
            <div aria-label="Carregando custos" className="grid gap-3">
              <Skeleton className="h-10 w-full" />
              <Skeleton className="h-10 w-full" />
              <Skeleton className="h-10 w-full" />
            </div>
          ) : shown.length === 0 ? (
            <EmptyState
              title={
                dirty ? 'Nenhum ingrediente corresponde aos filtros' : 'Nenhum ingrediente ainda'
              }
              description={
                dirty
                  ? 'Ajuste a busca ou limpe os filtros.'
                  : 'Cadastre ingredientes para registrar os custos.'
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
                caption="Custo dos ingredientes da organização"
                columns={columns}
                rows={shown}
                getRowKey={(row) => row.ingredientId}
              />
            </MotionReveal>
          )}
          {data && data.totalElements > 0 ? (
            <div className="mt-4 flex flex-wrap items-center justify-between gap-3">
              <p className="m-0 text-sm text-fg-muted">
                {data.totalElements} {data.totalElements === 1 ? 'ingrediente' : 'ingredientes'}
              </p>
              {data.totalPages > 1 ? (
                <Pagination
                  page={data.page + 1}
                  pages={data.totalPages}
                  onPage={(next) => setPage(next - 1)}
                />
              ) : null}
            </div>
          ) : null}
        </section>
        {recording && scope ? (
          <CostFormModal
            scope={scope}
            ingredient={recording}
            onClose={() => setRecording(null)}
            onSaved={() => {
              toast.push({
                variant: 'success',
                title: 'Custo registrado',
                description: recording.ingredientName,
              })
              setRecording(null)
              setVersion((value) => value + 1)
            }}
          />
        ) : null}
        {history && scope ? (
          <CostHistoryModal scope={scope} ingredient={history} onClose={() => setHistory(null)} />
        ) : null}
      </PageContainer>
    </main>
  )
}
