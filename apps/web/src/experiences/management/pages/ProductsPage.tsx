import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router'
import { Boxes, CheckCircle2, Plus, Tags } from 'lucide-react'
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
import {
  changeProductStatus,
  failureMessage,
  listCategories,
  listProducts,
  readSummary,
  type Product,
  type ProductSort,
  type StatusFilter,
} from '../catalog-api.ts'
import {
  CatalogStatusBadge,
  CatalogToolbar,
  ProductActions,
  ProductCard,
  ProductPrice,
  type ViewMode,
} from '../components/CatalogParts.tsx'
import { CatalogError } from '../components/CatalogFeedback.tsx'
import { ManagementSections } from '../components/ManagementNav.tsx'
import { ProductFormModal } from '../components/ProductFormModal.tsx'
import { scopeKey, useCatalogScope, useRemote } from '../useCatalog.ts'
import { useBusiness } from '../../organization/BusinessProvider.tsx'
import { listRecipes } from '../recipes/recipes-api.ts'
import { MenuPlacementsModal } from '../menu/components/MenuPlacementsModal.tsx'

const PAGE_SIZE = 12
const VIEW_KEY = 'brasea.catalog.view'

function initialView(): ViewMode {
  return window.localStorage.getItem(VIEW_KEY) === 'cards' ? 'cards' : 'table'
}

export function ProductsPage() {
  const { scope, canManage } = useCatalogScope()
  const toast = useToast()
  const [searchInput, setSearchInput] = useState('')
  const [search, setSearch] = useState('')
  const [categoryId, setCategoryId] = useState('')
  const [status, setStatus] = useState<StatusFilter>('ACTIVE')
  const [sort, setSort] = useState<ProductSort>('name,asc')
  const [page, setPage] = useState(0)
  const [view, setView] = useState<ViewMode>(initialView)
  const [editing, setEditing] = useState<Product | 'new' | null>(null)
  const [confirming, setConfirming] = useState<{
    product: Product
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
    () => ({ page, size: PAGE_SIZE, search, categoryId, status, sort }),
    [page, search, categoryId, status, sort],
  )
  const products = useRemote(
    scopeKey(scope, 'products', JSON.stringify(query), version),
    (signal) => listProducts(scope!, query, signal),
  )
  const summary = useRemote(scopeKey(scope, 'summary', version), (signal) =>
    readSummary(scope!, signal),
  )
  const categories = useRemote(scopeKey(scope, 'categories', version), (signal) =>
    listCategories(scope!, { page: 0, size: 100, search: '', status: 'ALL' }, signal),
  )
  const categoryItems = categories.state.status === 'ready' ? categories.state.data.items : []
  // Link somente leitura para a ficha ativa vinculada (ENG-017), só com recipes.read.
  const canReadRecipes = useBusiness().can('recipes.read')
  const canReadMenu = useBusiness().can('menu.read')
  const [placements, setPlacements] = useState<Product | null>(null)
  const linkedRecipes = useRemote(
    canReadRecipes ? scopeKey(scope, 'linked-recipes', version) : null,
    (signal) =>
      listRecipes(
        scope!,
        {
          page: 0,
          size: 100,
          search: '',
          status: 'ACTIVE',
          product: 'LINKED',
          productId: '',
          sort: 'name,asc',
        },
        signal,
      ),
  )
  const recipeByProduct = new Map(
    linkedRecipes.state.status === 'ready'
      ? linkedRecipes.state.data.items.flatMap((recipe) =>
          recipe.productId ? [[recipe.productId, recipe.id] as const] : [],
        )
      : [],
  )
  const dirty = Boolean(searchInput || categoryId || status !== 'ACTIVE' || sort !== 'name,asc')

  function refresh() {
    setVersion((value) => value + 1)
  }

  function clearFilters() {
    setSearchInput('')
    setSearch('')
    setCategoryId('')
    setStatus('ACTIVE')
    setSort('name,asc')
    setPage(0)
  }

  async function changeStatus() {
    if (!confirming || !scope || busy) return
    setBusy(true)
    const result = await changeProductStatus(scope, confirming.product, confirming.action)
    setBusy(false)
    if (!result.ok) {
      toast.push({
        variant: 'error',
        title: 'Nada foi alterado',
        description: failureMessage(result.failure),
      })
      setConfirming(null)
      refresh()
      return
    }
    toast.push({
      variant: 'success',
      title: confirming.action === 'archive' ? 'Produto arquivado' : 'Produto reativado',
      description: result.body.name,
    })
    setConfirming(null)
    refresh()
  }

  const actions = (product: Product) => (
    <ProductActions
      product={product}
      canManage={canManage}
      onEdit={(item) => setEditing(item)}
      onArchive={(item) => setConfirming({ product: item, action: 'archive' })}
      onReactivate={(item) => setConfirming({ product: item, action: 'reactivate' })}
    />
  )

  const columns: DataColumn<Product>[] = [
    {
      key: 'name',
      header: 'Produto',
      cell: (product) => (
        <div className="min-w-[12rem]">
          <p className="m-0 font-medium">{product.name}</p>
          {product.description ? (
            <p className="m-0 line-clamp-1 text-xs text-fg-muted">{product.description}</p>
          ) : null}
        </div>
      ),
    },
    {
      key: 'sku',
      header: 'SKU',
      cell: (product) => <span className="font-mono text-xs">{product.sku}</span>,
    },
    { key: 'category', header: 'Categoria', cell: (product) => product.categoryName },
    {
      key: 'price',
      header: 'Preço base',
      cell: (product) => (
        <ProductPrice amount={product.basePrice.amount} currency={product.basePrice.currency} />
      ),
    },
    {
      key: 'status',
      header: 'Status',
      cell: (product) => <CatalogStatusBadge status={product.status} />,
    },
    ...(canReadRecipes
      ? [
          {
            key: 'recipe',
            header: 'Ficha técnica',
            cell: (product: Product) => {
              const recipeId = recipeByProduct.get(product.id)
              return recipeId ? (
                <Link
                  to={`/app/management/recipes/${recipeId}`}
                  className="brasea-halo-focus rounded text-sm font-medium text-primary"
                  aria-label={`Ficha técnica de ${product.name}`}
                >
                  Ver ficha
                </Link>
              ) : (
                <span className="text-sm text-fg-muted">—</span>
              )
            },
          },
        ]
      : []),
    ...(canReadMenu
      ? [
          {
            key: 'menu',
            header: 'Cardápios',
            cell: (product: Product) => (
              <Button
                variant="ghost"
                aria-label={`Cardápios com ${product.name}`}
                onClick={() => setPlacements(product)}
              >
                Ver unidades
              </Button>
            ),
          },
        ]
      : []),
    ...(canManage ? [{ key: 'actions', header: 'Ações', cell: actions }] : []),
  ]

  const state = products.state
  const data = state.status === 'ready' ? state.data : state.status === 'loading' ? null : null
  const shown =
    state.status === 'ready'
      ? state.data.items
      : state.status === 'loading'
        ? (state.previous?.items ?? null)
        : null
  const totals = summary.state.status === 'ready' ? summary.state.data : null

  return (
    <main className="px-4 pt-6 pb-16 sm:px-8">
      <PageContainer>
        <Breadcrumb
          items={[
            { label: 'Workspace' },
            { label: 'Management' },
            { label: 'Produtos', current: true },
          ]}
        />
        <PageHeader
          eyebrow="Management · Catálogo"
          title="Produtos"
          description="Produtos comercializáveis da organização, compartilhados pelas unidades. Preço base de catálogo, sem custo nem estoque."
          actions={
            <div className="flex flex-wrap items-center gap-3">
              <Link
                to="/app/management/categories"
                className="brasea-halo-focus inline-flex min-h-11 items-center rounded-full px-3 text-sm font-medium text-primary"
              >
                Gerenciar categorias
              </Link>
              {canManage ? (
                <Button
                  leftIcon={<Plus aria-hidden="true" size={18} />}
                  onClick={() => setEditing('new')}
                >
                  Novo produto
                </Button>
              ) : null}
            </div>
          }
        />
        <ManagementSections />
        {!canManage ? (
          <p className="m-0 text-sm text-fg-muted" role="note">
            Consulta somente leitura. A gestão do catálogo exige a permissão catalog.manage.
          </p>
        ) : null}
        <section aria-label="Indicadores do catálogo" className="grid gap-4 sm:grid-cols-3">
          <MetricCard
            icon={<Boxes size={18} />}
            label="Total de produtos"
            value={totals ? String(totals.totalProducts) : undefined}
            loading={!totals && summary.state.status !== 'failed'}
            error={summary.state.status === 'failed' ? 'Indisponível' : undefined}
          />
          <MetricCard
            icon={<CheckCircle2 size={18} />}
            label="Produtos ativos"
            value={totals ? String(totals.activeProducts) : undefined}
            loading={!totals && summary.state.status !== 'failed'}
            error={summary.state.status === 'failed' ? 'Indisponível' : undefined}
          />
          <MetricCard
            icon={<Tags size={18} />}
            label="Categorias ativas"
            value={totals ? String(totals.activeCategories) : undefined}
            loading={!totals && summary.state.status !== 'failed'}
            error={summary.state.status === 'failed' ? 'Indisponível' : undefined}
          />
        </section>
        <CatalogToolbar
          search={searchInput}
          onSearch={setSearchInput}
          categories={categoryItems}
          categoryId={categoryId}
          onCategory={(value) => {
            setCategoryId(value)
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
          aria-label="Produtos"
          aria-busy={state.status === 'loading'}
          className="brasea-card p-3 sm:p-5"
        >
          {state.status === 'failed' ? (
            <CatalogError failure={state.failure} onRetry={products.reload} />
          ) : shown === null ? (
            <div aria-label="Carregando produtos" className="grid gap-3">
              <Skeleton className="h-10 w-full" />
              <Skeleton className="h-10 w-full" />
              <Skeleton className="h-10 w-full" />
            </div>
          ) : shown.length === 0 ? (
            <EmptyState
              title={dirty ? 'Nenhum produto corresponde aos filtros' : 'Nenhum produto ainda'}
              description={
                dirty
                  ? 'Ajuste a busca ou limpe os filtros.'
                  : canManage
                    ? 'Cadastre o primeiro produto comercializável da organização.'
                    : 'O catálogo da organização ainda está vazio.'
              }
              action={
                dirty ? (
                  <Button variant="outline" onClick={clearFilters}>
                    Limpar filtros
                  </Button>
                ) : canManage ? (
                  <Button onClick={() => setEditing('new')}>Novo produto</Button>
                ) : undefined
              }
            />
          ) : view === 'table' ? (
            <MotionReveal key="table">
              <DataTable
                caption="Produtos do catálogo"
                columns={columns}
                rows={shown}
                getRowKey={(row) => row.id}
              />
            </MotionReveal>
          ) : (
            <ul
              className="m-0 grid list-none gap-4 p-0 sm:grid-cols-2 xl:grid-cols-3"
              aria-label="Produtos em cards"
            >
              {shown.map((product, index) => (
                <li key={product.id}>
                  <MotionReveal delay={Math.min(index, 8) * 50} className="h-full">
                    <ProductCard product={product} actions={actions(product)} />
                  </MotionReveal>
                </li>
              ))}
            </ul>
          )}
          {data && data.totalPages > 1 ? (
            <div className="mt-4 flex flex-wrap items-center justify-between gap-3">
              <p className="m-0 text-sm text-fg-muted">
                {data.totalElements} {data.totalElements === 1 ? 'produto' : 'produtos'}
              </p>
              <Pagination
                page={data.page + 1}
                pages={data.totalPages}
                onPage={(next) => setPage(next - 1)}
              />
            </div>
          ) : data ? (
            <p className="m-0 mt-4 text-sm text-fg-muted">
              {data.totalElements} {data.totalElements === 1 ? 'produto' : 'produtos'}
            </p>
          ) : null}
        </section>
      </PageContainer>
      {editing && scope ? (
        <ProductFormModal
          scope={scope}
          product={editing === 'new' ? null : editing}
          categories={categoryItems}
          onClose={() => setEditing(null)}
          onSaved={(product, created) => {
            setEditing(null)
            toast.push({
              variant: 'success',
              title: created ? 'Produto criado' : 'Produto atualizado',
              description: product.name,
            })
            refresh()
          }}
        />
      ) : null}
      {placements ? (
        <MenuPlacementsModal
          productId={placements.id}
          productName={placements.name}
          onClose={() => setPlacements(null)}
        />
      ) : null}
      <ConfirmDialog
        open={confirming !== null}
        title={confirming?.action === 'archive' ? 'Arquivar produto' : 'Reativar produto'}
        description={
          confirming?.action === 'archive'
            ? `${confirming.product.name} sai da lista de ativos e continua consultável no filtro de arquivados. Nada é excluído e ele pode ser reativado.`
            : `${confirming?.product.name ?? ''} volta para a lista de ativos. A categoria precisa estar ativa.`
        }
        confirmLabel={confirming?.action === 'archive' ? 'Arquivar' : 'Reativar'}
        loading={busy}
        onClose={() => setConfirming(null)}
        onConfirm={() => void changeStatus()}
      />
    </main>
  )
}
