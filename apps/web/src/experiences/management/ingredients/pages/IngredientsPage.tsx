import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router'
import { CheckCircle2, Droplets, Hash, Layers, Plus, Scale, Wheat } from 'lucide-react'
import {
  Breadcrumb,
  Button,
  ConfirmDialog,
  DataTable,
  EmptyState,
  MetricCard,
  MotionReveal,
  PageContainer,
  PageHeader,
  Pagination,
  Skeleton,
  useToast,
  type DataColumn,
} from '@brasea/ui'
import type { StatusFilter } from '../../api.ts'
import { CatalogStatusBadge } from '../../components/CatalogParts.tsx'
import { ManagementSections } from '../../components/ManagementNav.tsx'
import { scopeKey, useManagementScope, useRemote } from '../../useCatalog.ts'
import {
  changeIngredientStatus,
  ingredientFailureMessage,
  listIngredientCategories,
  listIngredients,
  readIngredientSummary,
  type Ingredient,
  type IngredientSort,
} from '../ingredients-api.ts'
import {
  keepCompatibleUnit,
  type MeasurementDimension,
  type MeasurementUnit,
} from '../measurement.ts'
import { IngredientFormModal } from '../components/IngredientFormModal.tsx'
import {
  DimensionMark,
  IngredientActions,
  IngredientCard,
  IngredientError,
  IngredientToolbar,
  MeasureLabel,
  type ViewMode,
} from '../components/IngredientParts.tsx'

const PAGE_SIZE = 12
const VIEW_KEY = 'brasea.ingredients.view'

function initialView(): ViewMode {
  return window.localStorage.getItem(VIEW_KEY) === 'cards' ? 'cards' : 'table'
}

/**
 * Ingredientes da organização (ENG-015). Cadastro e unidade base, sem estoque, custo,
 * fornecedor ou receita. Tudo vem da API real; o servidor decide cada chamada.
 */
export function IngredientsPage() {
  const { scope, canManage } = useManagementScope('ingredients.read', 'ingredients.manage')
  const toast = useToast()
  const [searchInput, setSearchInput] = useState('')
  const [search, setSearch] = useState('')
  const [categoryId, setCategoryId] = useState('')
  const [dimension, setDimension] = useState<MeasurementDimension | ''>('')
  const [baseUnit, setBaseUnit] = useState<MeasurementUnit | ''>('')
  const [status, setStatus] = useState<StatusFilter>('ACTIVE')
  const [sort, setSort] = useState<IngredientSort>('name,asc')
  const [page, setPage] = useState(0)
  const [view, setView] = useState<ViewMode>(initialView)
  const [editing, setEditing] = useState<Ingredient | 'new' | null>(null)
  const [confirming, setConfirming] = useState<{
    ingredient: Ingredient
    action: 'archive' | 'reactivate'
  } | null>(null)
  const [busy, setBusy] = useState(false)
  const [version, setVersion] = useState(0)

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setSearch(searchInput.trim())
      setPage(0)
    }, 300)
    return () => window.clearTimeout(timer)
  }, [searchInput])

  useEffect(() => {
    window.localStorage.setItem(VIEW_KEY, view)
  }, [view])

  const query = useMemo(
    () => ({ page, size: PAGE_SIZE, search, categoryId, dimension, baseUnit, status, sort }),
    [page, search, categoryId, dimension, baseUnit, status, sort],
  )
  const ingredients = useRemote(
    scopeKey(scope, 'ingredients', JSON.stringify(query), version),
    (signal) => listIngredients(scope!, query, signal),
  )
  const summary = useRemote(scopeKey(scope, 'ingredient-summary', version), (signal) =>
    readIngredientSummary(scope!, signal),
  )
  const categories = useRemote(scopeKey(scope, 'ingredient-categories', version), (signal) =>
    listIngredientCategories(scope!, { page: 0, size: 100, search: '', status: 'ALL' }, signal),
  )
  const categoryItems = categories.state.status === 'ready' ? categories.state.data.items : []
  const dirty = Boolean(
    searchInput ||
    categoryId ||
    dimension ||
    baseUnit ||
    status !== 'ACTIVE' ||
    sort !== 'name,asc',
  )

  function refresh() {
    setVersion((value) => value + 1)
  }

  function clearFilters() {
    setSearchInput('')
    setSearch('')
    setCategoryId('')
    setDimension('')
    setBaseUnit('')
    setStatus('ACTIVE')
    setSort('name,asc')
    setPage(0)
  }

  async function changeStatus() {
    if (!confirming || !scope || busy) return
    setBusy(true)
    const result = await changeIngredientStatus(scope, confirming.ingredient, confirming.action)
    setBusy(false)
    if (!result.ok) {
      toast.push({
        variant: 'error',
        title: 'Nada foi alterado',
        description: ingredientFailureMessage(result.failure),
      })
      setConfirming(null)
      refresh()
      return
    }
    toast.push({
      variant: 'success',
      title: confirming.action === 'archive' ? 'Ingrediente arquivado' : 'Ingrediente reativado',
      description: result.body.name,
    })
    setConfirming(null)
    refresh()
  }

  const actions = (ingredient: Ingredient) => (
    <IngredientActions
      ingredient={ingredient}
      canManage={canManage}
      onEdit={(item) => setEditing(item)}
      onArchive={(item) => setConfirming({ ingredient: item, action: 'archive' })}
      onReactivate={(item) => setConfirming({ ingredient: item, action: 'reactivate' })}
    />
  )

  const columns: DataColumn<Ingredient>[] = [
    {
      key: 'name',
      header: 'Ingrediente',
      cell: (ingredient) => (
        <div className="flex min-w-[12rem] items-center gap-3">
          <DimensionMark
            dimension={ingredient.measurementDimension}
            archived={ingredient.status === 'ARCHIVED'}
            className="size-9"
          />
          <div className="min-w-0">
            <p className="m-0 font-medium">{ingredient.name}</p>
            {ingredient.description ? (
              <p className="m-0 line-clamp-1 text-xs text-fg-muted">{ingredient.description}</p>
            ) : null}
          </div>
        </div>
      ),
    },
    {
      key: 'code',
      header: 'Código',
      cell: (ingredient) => <span className="font-mono text-xs">{ingredient.code ?? '—'}</span>,
    },
    {
      key: 'category',
      header: 'Categoria',
      cell: (ingredient) => ingredient.categoryName ?? 'Sem categoria',
    },
    {
      key: 'measure',
      header: 'Medida',
      cell: (ingredient) => <MeasureLabel ingredient={ingredient} />,
    },
    {
      key: 'status',
      header: 'Status',
      cell: (ingredient) => <CatalogStatusBadge status={ingredient.status} />,
    },
    ...(canManage ? [{ key: 'actions', header: 'Ações', cell: actions }] : []),
  ]

  const state = ingredients.state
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
  const label = (total: number) => (total === 1 ? 'ingrediente' : 'ingredientes')

  return (
    <main className="px-4 pt-6 pb-16 sm:px-8">
      <PageContainer>
        <Breadcrumb
          items={[
            { label: 'Workspace' },
            { label: 'Management' },
            { label: 'Ingredientes', current: true },
          ]}
        />
        <PageHeader
          eyebrow="Management · Insumos"
          title="Ingredientes"
          description="Insumos da organização com dimensão e unidade base. Sem estoque, custo nem fornecedor neste cadastro."
          actions={
            <div className="flex flex-wrap items-center gap-3">
              <Link
                to="/app/management/ingredient-categories"
                className="brasea-halo-focus inline-flex min-h-11 items-center rounded-full px-3 text-sm font-medium text-primary"
              >
                Gerenciar categorias
              </Link>
              {canManage ? (
                <Button
                  leftIcon={<Plus aria-hidden="true" size={18} />}
                  onClick={() => setEditing('new')}
                >
                  Novo ingrediente
                </Button>
              ) : null}
            </div>
          }
        />
        <ManagementSections />
        {!canManage ? (
          <p className="m-0 text-sm text-fg-muted" role="note">
            Consulta somente leitura. A gestão de ingredientes exige a permissão ingredients.manage.
          </p>
        ) : null}
        <section
          aria-label="Indicadores de ingredientes"
          className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3 2xl:grid-cols-6"
        >
          <MetricCard
            icon={<Wheat size={18} />}
            label="Total de ingredientes"
            {...metric(totals?.totalIngredients)}
          />
          <MetricCard
            icon={<CheckCircle2 size={18} />}
            label="Ingredientes ativos"
            {...metric(totals?.activeIngredients)}
          />
          <MetricCard
            icon={<Layers size={18} />}
            label="Categorias ativas"
            {...metric(totals?.activeCategories)}
          />
          <MetricCard
            icon={<Scale size={18} />}
            label="Ativos por massa"
            {...metric(totals?.activeByDimension.MASS)}
          />
          <MetricCard
            icon={<Droplets size={18} />}
            label="Ativos por volume"
            {...metric(totals?.activeByDimension.VOLUME)}
          />
          <MetricCard
            icon={<Hash size={18} />}
            label="Ativos por contagem"
            {...metric(totals?.activeByDimension.COUNT)}
          />
        </section>
        <IngredientToolbar
          search={searchInput}
          onSearch={setSearchInput}
          categories={categoryItems}
          categoryId={categoryId}
          onCategory={(value) => {
            setCategoryId(value)
            setPage(0)
          }}
          dimension={dimension}
          onDimension={(value) => {
            setDimension(value)
            setBaseUnit((current) => keepCompatibleUnit(value, current))
            setPage(0)
          }}
          baseUnit={baseUnit}
          onBaseUnit={(value) => {
            setBaseUnit(value)
            setPage(0)
          }}
          status={status}
          onStatus={(value) => {
            setStatus(value)
            setPage(0)
          }}
          sort={sort}
          onSort={(value) => {
            setSort(value)
            setPage(0)
          }}
          view={view}
          onView={setView}
          onClear={clearFilters}
          dirty={dirty}
        />
        <section
          aria-label="Ingredientes"
          aria-busy={state.status === 'loading'}
          className="brasea-card p-3 sm:p-5"
        >
          {state.status === 'failed' ? (
            <IngredientError failure={state.failure} onRetry={ingredients.reload} />
          ) : shown === null ? (
            <div aria-label="Carregando ingredientes" className="grid gap-3">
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
                  : canManage
                    ? 'Cadastre o primeiro ingrediente com a dimensão e a unidade base.'
                    : 'O cadastro de ingredientes da organização ainda está vazio.'
              }
              action={
                dirty ? (
                  <Button variant="outline" onClick={clearFilters}>
                    Limpar filtros
                  </Button>
                ) : canManage ? (
                  <Button onClick={() => setEditing('new')}>Novo ingrediente</Button>
                ) : undefined
              }
            />
          ) : view === 'table' ? (
            <MotionReveal key="table">
              <DataTable
                caption="Ingredientes da organização"
                columns={columns}
                rows={shown}
                getRowKey={(row) => row.id}
              />
            </MotionReveal>
          ) : (
            <ul
              className="m-0 grid list-none gap-4 p-0 sm:grid-cols-2 xl:grid-cols-3"
              aria-label="Ingredientes em cards"
            >
              {shown.map((ingredient, index) => (
                <li key={ingredient.id}>
                  <MotionReveal delay={Math.min(index, 8) * 50} className="h-full">
                    <IngredientCard ingredient={ingredient} actions={actions(ingredient)} />
                  </MotionReveal>
                </li>
              ))}
            </ul>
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
      </PageContainer>
      {editing && scope ? (
        <IngredientFormModal
          scope={scope}
          ingredient={editing === 'new' ? null : editing}
          categories={categoryItems}
          onClose={() => setEditing(null)}
          onSaved={(ingredient, created) => {
            setEditing(null)
            toast.push({
              variant: 'success',
              title: created ? 'Ingrediente criado' : 'Ingrediente atualizado',
              description: ingredient.name,
            })
            refresh()
          }}
        />
      ) : null}
      <ConfirmDialog
        open={confirming !== null}
        title={confirming?.action === 'archive' ? 'Arquivar ingrediente' : 'Reativar ingrediente'}
        description={
          confirming?.action === 'archive'
            ? `${confirming.ingredient.name} sai da lista de ativos e continua consultável no filtro de arquivados. Nada é excluído e ele pode ser reativado.`
            : `${confirming?.ingredient.name ?? ''} volta para a lista de ativos. Se tiver categoria, ela precisa estar ativa.`
        }
        confirmLabel={confirming?.action === 'archive' ? 'Arquivar' : 'Reativar'}
        loading={busy}
        onClose={() => setConfirming(null)}
        onConfirm={() => void changeStatus()}
      />
    </main>
  )
}
