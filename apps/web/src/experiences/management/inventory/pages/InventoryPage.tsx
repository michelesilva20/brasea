import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router'
import {
  ArrowLeftRight,
  CircleOff,
  History,
  PackageCheck,
  Plus,
  TriangleAlert,
  Wheat,
  X,
} from 'lucide-react'
import {
  Alert,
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
import { CatalogStatusBadge } from '../../components/CatalogParts.tsx'
import { ManagementSections } from '../../components/ManagementNav.tsx'
import { scopeKey, useRemote } from '../../useCatalog.ts'
import { listIngredientCategories } from '../../ingredients/ingredients-api.ts'
import { DimensionMark } from '../../ingredients/components/IngredientParts.tsx'
import {
  DIMENSIONS,
  isDimension,
  type MeasurementDimension,
} from '../../ingredients/measurement.ts'
import { formatDecimal, isPositiveStock } from '../decimal.ts'
import {
  inventoryFailureMessage,
  listBalances,
  readInventorySummary,
  recordableTypes,
  type BalanceSort,
  type IngredientStatusFilter,
  type StockBalance,
  type StockFilter,
} from '../inventory-api.ts'
import { useInventoryScope } from '../useInventoryScope.ts'
import { MovementFormModal } from '../components/MovementFormModal.tsx'
import {
  formatMoment,
  InventoryError,
  Quantity,
  UnitRequired,
} from '../components/InventoryParts.tsx'

const PAGE_SIZE = 12

const SORT_OPTIONS: Array<[BalanceSort, string]> = [
  ['name,asc', 'Nome (A–Z)'],
  ['name,desc', 'Nome (Z–A)'],
  ['onHand,desc', 'Maior saldo'],
  ['onHand,asc', 'Menor saldo'],
  ['lastMovementAt,desc', 'Movimentação recente'],
]

/**
 * Estoque da unidade (ENG-016, MGT-005). Saldo real por ingrediente, contado no banco e
 * guardado na unidade canônica; aqui aparece na unidade base do ingrediente. Sem custo,
 * lote, validade ou estoque mínimo. Tudo vem da API real; o servidor decide cada chamada.
 */
export function InventoryPage() {
  const { scope, missingUnit, unitName, canManage, canCount } = useInventoryScope()
  const toast = useToast()
  const types = recordableTypes(canManage, canCount)
  const [searchInput, setSearchInput] = useState('')
  const [search, setSearch] = useState('')
  const [categoryId, setCategoryId] = useState('')
  const [dimension, setDimension] = useState<MeasurementDimension | ''>('')
  const [stock, setStock] = useState<StockFilter>('ALL')
  const [ingredientStatus, setIngredientStatus] = useState<IngredientStatusFilter>('ACTIVE')
  const [sort, setSort] = useState<BalanceSort>('name,asc')
  const [page, setPage] = useState(0)
  const [recording, setRecording] = useState<{ ingredientId: string | null } | null>(null)
  const [version, setVersion] = useState(0)

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setSearch(searchInput.trim())
      setPage(0)
    }, 300)
    return () => window.clearTimeout(timer)
  }, [searchInput])

  const query = useMemo(
    () => ({ page, size: PAGE_SIZE, search, categoryId, dimension, ingredientStatus, stock, sort }),
    [page, search, categoryId, dimension, ingredientStatus, stock, sort],
  )
  const balances = useRemote(
    scopeKey(scope, 'balances', JSON.stringify(query), version),
    (signal) => listBalances(scope!, query, signal),
  )
  const summary = useRemote(scopeKey(scope, 'inventory-summary', version), (signal) =>
    readInventorySummary(scope!, signal),
  )
  const categories = useRemote(scopeKey(scope, 'ingredient-categories'), (signal) =>
    listIngredientCategories(scope!, { page: 0, size: 100, search: '', status: 'ALL' }, signal),
  )
  // Opções do formulário: todos os ingredientes, inclusive arquivados (aceitam saídas).
  const options = useRemote(
    recording ? scopeKey(scope, 'balance-options', version) : null,
    (signal) =>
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
  const categoryItems = categories.state.status === 'ready' ? categories.state.data.items : []
  const dirty = Boolean(
    searchInput ||
    categoryId ||
    dimension ||
    stock !== 'ALL' ||
    ingredientStatus !== 'ACTIVE' ||
    sort !== 'name,asc',
  )

  function clearFilters() {
    setSearchInput('')
    setSearch('')
    setCategoryId('')
    setDimension('')
    setStock('ALL')
    setIngredientStatus('ACTIVE')
    setSort('name,asc')
    setPage(0)
  }

  const columns: DataColumn<StockBalance>[] = [
    {
      key: 'name',
      header: 'Ingrediente',
      cell: (item) => (
        <div className="flex min-w-[12rem] items-center gap-3">
          <DimensionMark
            dimension={item.measurementDimension}
            archived={item.ingredientStatus === 'ARCHIVED'}
            className="size-9"
          />
          <div className="min-w-0">
            <p className="m-0 font-medium">{item.ingredientName}</p>
            <p className="m-0 text-xs text-fg-muted">{item.categoryName ?? 'Sem categoria'}</p>
          </div>
        </div>
      ),
    },
    {
      key: 'onHand',
      header: 'Saldo',
      cell: (item) => (
        <span className="inline-flex items-center gap-2">
          <Quantity
            value={item.onHandInBaseUnit}
            unit={item.baseUnit}
            className={
              isPositiveStock(item.onHand)
                ? 'font-semibold whitespace-nowrap [font-variant-numeric:tabular-nums]'
                : 'font-semibold whitespace-nowrap text-fg-muted [font-variant-numeric:tabular-nums]'
            }
          />
          {!isPositiveStock(item.onHand) ? (
            <span className="text-xs text-fg-muted">sem saldo</span>
          ) : null}
        </span>
      ),
    },
    {
      key: 'canonical',
      header: 'Unidade canônica',
      cell: (item) => <Quantity value={item.onHand} unit={item.canonicalUnit} />,
    },
    {
      key: 'last',
      header: 'Última movimentação',
      cell: (item) => (
        <span className="whitespace-nowrap">{formatMoment(item.lastMovementAt)}</span>
      ),
    },
    {
      key: 'status',
      header: 'Ingrediente',
      cell: (item) => <CatalogStatusBadge status={item.ingredientStatus} />,
    },
    {
      key: 'actions',
      header: 'Ações',
      cell: (item) => (
        <div className="flex flex-wrap gap-2">
          {types.length > 0 ? (
            <Button
              variant="secondary"
              leftIcon={<ArrowLeftRight aria-hidden="true" size={16} />}
              onClick={() => setRecording({ ingredientId: item.ingredientId })}
              aria-label={`Movimentar ${item.ingredientName}`}
            >
              Movimentar
            </Button>
          ) : null}
          <Link
            to={`/app/management/inventory/movements?ingredientId=${encodeURIComponent(item.ingredientId)}`}
            className="brasea-halo-focus inline-flex min-h-11 items-center gap-1 rounded-full px-3 text-sm font-medium text-primary"
            aria-label={`Histórico de ${item.ingredientName}`}
          >
            <History aria-hidden="true" size={16} />
            Histórico
          </Link>
        </div>
      ),
    },
  ]

  const state = balances.state
  const data = state.status === 'ready' ? state.data : null
  const shown =
    state.status === 'ready'
      ? state.data.items
      : state.status === 'loading'
        ? (state.previous?.items ?? null)
        : null
  const totals = summary.state.status === 'ready' ? summary.state.data : null
  const metric = (value: number | undefined) => ({
    value: totals && value !== undefined ? formatDecimal(String(value)) : undefined,
    loading: !totals && summary.state.status !== 'failed',
    error: summary.state.status === 'failed' ? 'Indisponível' : undefined,
  })
  const label = (total: number) => (total === 1 ? 'ingrediente' : 'ingredientes')
  const optionItems = options.state.status === 'ready' ? options.state.data.items : null
  const optionsFailure = options.state.status === 'failed' ? options.state.failure : null

  return (
    <main className="px-4 pt-6 pb-16 sm:px-8">
      <PageContainer>
        <Breadcrumb
          items={[
            { label: 'Workspace' },
            { label: 'Management' },
            { label: 'Estoque', current: true },
          ]}
        />
        <PageHeader
          eyebrow={`Management · Estoque${unitName ? ` · ${unitName}` : ''}`}
          title="Estoque"
          description="Saldo real de cada ingrediente nesta unidade. Cada mudança fica registrada no histórico e não é apagada; correções são feitas por estorno."
          actions={
            <div className="flex flex-wrap items-center gap-3">
              <Link
                to="/app/management/inventory/movements"
                className="brasea-halo-focus inline-flex min-h-11 items-center rounded-full px-3 text-sm font-medium text-primary"
              >
                Ver movimentações
              </Link>
              {types.length > 0 && scope ? (
                <Button
                  leftIcon={<Plus aria-hidden="true" size={18} />}
                  onClick={() => setRecording({ ingredientId: null })}
                >
                  Registrar movimentação
                </Button>
              ) : null}
            </div>
          }
        />
        <ManagementSections />
        {recording && optionsFailure ? (
          <Alert variant="error" title="Não foi possível abrir o registro">
            <span className="flex flex-wrap items-center gap-3">
              {inventoryFailureMessage(optionsFailure)}
              <Button variant="ghost" onClick={() => setRecording(null)}>
                Fechar
              </Button>
            </span>
          </Alert>
        ) : null}
        {types.length === 0 ? (
          <p className="m-0 text-sm text-fg-muted" role="note">
            Consulta somente leitura. Registrar movimentações exige inventory.manage ou
            inventory.count.
          </p>
        ) : !canManage ? (
          <p className="m-0 text-sm text-fg-muted" role="note">
            Seu vínculo registra contagens e perdas nesta unidade. Entradas, ajustes e estornos
            exigem inventory.manage.
          </p>
        ) : null}
        {missingUnit ? (
          <section className="brasea-card p-5">
            <UnitRequired />
          </section>
        ) : (
          <>
            <section
              aria-label="Indicadores de estoque"
              className="grid gap-4 sm:grid-cols-2 xl:grid-cols-5"
            >
              <MetricCard
                icon={<Wheat size={18} />}
                label="Ingredientes ativos"
                {...metric(totals?.activeIngredients)}
              />
              <MetricCard
                icon={<PackageCheck size={18} />}
                label="Com saldo"
                {...metric(totals?.inStock)}
              />
              <MetricCard
                icon={<CircleOff size={18} />}
                label="Sem saldo"
                {...metric(totals?.outOfStock)}
              />
              <MetricCard
                icon={<ArrowLeftRight size={18} />}
                label="Movimentações em 7 dias"
                {...metric(totals?.movementsLast7Days)}
              />
              <MetricCard
                icon={<TriangleAlert size={18} />}
                label="Perdas em 7 dias"
                {...metric(totals?.lossesLast7Days)}
              />
            </section>
            <FilterBar label="Filtros de estoque">
              <div className="grid w-full gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-[minmax(14rem,1.6fr)_repeat(5,minmax(8rem,1fr))]">
                <SearchInput
                  label="Buscar por nome ou código"
                  value={searchInput}
                  maxLength={100}
                  onChange={(event) => setSearchInput(event.target.value)}
                />
                <Select
                  label="Categoria"
                  value={categoryId}
                  onChange={(event) => {
                    setCategoryId(event.target.value)
                    setPage(0)
                  }}
                >
                  <option value="">Todas</option>
                  {categoryItems.map((category) => (
                    <option key={category.id} value={category.id}>
                      {category.name}
                      {category.status === 'ARCHIVED' ? ' (arquivada)' : ''}
                    </option>
                  ))}
                </Select>
                <Select
                  label="Dimensão"
                  value={dimension}
                  onChange={(event) => {
                    const value = event.target.value
                    setDimension(isDimension(value) ? value : '')
                    setPage(0)
                  }}
                >
                  <option value="">Todas</option>
                  {DIMENSIONS.map((item) => (
                    <option key={item.value} value={item.value}>
                      {item.label}
                    </option>
                  ))}
                </Select>
                <Select
                  label="Saldo"
                  value={stock}
                  onChange={(event) => {
                    setStock(event.target.value as StockFilter)
                    setPage(0)
                  }}
                >
                  <option value="ALL">Todos</option>
                  <option value="IN_STOCK">Com saldo</option>
                  <option value="OUT_OF_STOCK">Sem saldo</option>
                </Select>
                <Select
                  label="Ingredientes"
                  value={ingredientStatus}
                  onChange={(event) => {
                    setIngredientStatus(event.target.value as IngredientStatusFilter)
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
                    setSort(event.target.value as BalanceSort)
                    setPage(0)
                  }}
                >
                  {SORT_OPTIONS.map(([value, text]) => (
                    <option key={value} value={value}>
                      {text}
                    </option>
                  ))}
                </Select>
                {dirty ? (
                  <div className="flex items-center sm:col-span-2 lg:col-span-3 xl:col-span-6">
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
              aria-label="Saldos da unidade"
              aria-busy={state.status === 'loading'}
              className="brasea-card p-3 sm:p-5"
            >
              {state.status === 'failed' ? (
                <InventoryError failure={state.failure} onRetry={balances.reload} />
              ) : shown === null ? (
                <div aria-label="Carregando saldos" className="grid gap-3">
                  <Skeleton className="h-10 w-full" />
                  <Skeleton className="h-10 w-full" />
                  <Skeleton className="h-10 w-full" />
                </div>
              ) : shown.length === 0 ? (
                <EmptyState
                  title={
                    dirty
                      ? 'Nenhum ingrediente corresponde aos filtros'
                      : 'Nenhum ingrediente ainda'
                  }
                  description={
                    dirty
                      ? 'Ajuste a busca ou limpe os filtros.'
                      : 'O estoque acompanha os ingredientes cadastrados. Cadastre ingredientes para começar.'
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
                    caption="Saldos de ingredientes na unidade"
                    columns={columns}
                    rows={shown}
                    getRowKey={(row) => row.ingredientId}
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
      {recording && scope && optionItems ? (
        <MovementFormModal
          scope={scope}
          unitName={unitName}
          items={optionItems}
          types={types}
          initialIngredientId={recording.ingredientId}
          onClose={() => setRecording(null)}
          onSaved={(movement) => {
            setRecording(null)
            toast.push({
              variant: 'success',
              title: 'Movimentação registrada',
              description: `${movement.ingredientName}: saldo atualizado.`,
            })
            setVersion((value) => value + 1)
          }}
        />
      ) : null}
    </main>
  )
}
