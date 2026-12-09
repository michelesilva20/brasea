import { useEffect, useMemo, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { Archive, BookOpen, CheckCircle2, FilePen, Link2Off, PackageX, Plus, X } from 'lucide-react'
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
  type DataColumn,
} from '@brasea/ui'
import type { StatusFilter } from '../../api.ts'
import { CatalogStatusBadge } from '../../components/CatalogParts.tsx'
import { ManagementSections } from '../../components/ManagementNav.tsx'
import { scopeKey, useManagementScope, useRemote } from '../../useCatalog.ts'
import {
  listRecipes,
  readRecipeSummary,
  type ProductLink,
  type RecipeListItem,
  type RecipeSort,
} from '../recipes-api.ts'
import { PublicationBadge, RecipeError, formatWhen } from '../components/RecipeParts.tsx'

const PAGE_SIZE = 12

const SORTS: ReadonlyArray<{ value: RecipeSort; label: string }> = [
  { value: 'name,asc', label: 'Nome (A–Z)' },
  { value: 'name,desc', label: 'Nome (Z–A)' },
  { value: 'updatedAt,desc', label: 'Alteradas recentemente' },
  { value: 'createdAt,desc', label: 'Criadas recentemente' },
]

/**
 * Fichas técnicas da organização (ENG-017, MGT-008). Indicadores, busca, filtros e
 * paginação vêm da API real. Sem custo, margem ou preço: isso fica para a ENG-018.
 */
export function RecipesPage() {
  const { scope, canManage } = useManagementScope('recipes.read', 'recipes.manage')
  const [params, setParams] = useSearchParams()
  const productId = params.get('productId') ?? ''
  const [searchInput, setSearchInput] = useState('')
  const [search, setSearch] = useState('')
  const [status, setStatus] = useState<StatusFilter>('ACTIVE')
  const [product, setProduct] = useState<ProductLink>('')
  const [sort, setSort] = useState<RecipeSort>('name,asc')
  const [page, setPage] = useState(0)

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setSearch(searchInput.trim())
      setPage(0)
    }, 300)
    return () => window.clearTimeout(timer)
  }, [searchInput])

  const query = useMemo(
    () => ({ page, size: PAGE_SIZE, search, status, product, productId, sort }),
    [page, search, status, product, productId, sort],
  )
  const recipes = useRemote(scopeKey(scope, 'recipes', JSON.stringify(query)), (signal) =>
    listRecipes(scope!, query, signal),
  )
  const summary = useRemote(scopeKey(scope, 'recipe-summary'), (signal) =>
    readRecipeSummary(scope!, signal),
  )
  const dirty = Boolean(
    searchInput || status !== 'ACTIVE' || product || productId || sort !== 'name,asc',
  )

  function clearFilters() {
    setSearchInput('')
    setSearch('')
    setStatus('ACTIVE')
    setProduct('')
    setSort('name,asc')
    setPage(0)
    if (productId) setParams({}, { replace: true })
  }

  const columns: DataColumn<RecipeListItem>[] = [
    {
      key: 'name',
      header: 'Ficha técnica',
      cell: (recipe) => (
        <div className="min-w-[12rem]">
          <Link
            to={`/app/management/recipes/${recipe.id}`}
            className="brasea-halo-focus rounded font-medium text-fg hover:text-primary"
          >
            {recipe.name}
          </Link>
          {recipe.description ? (
            <p className="m-0 line-clamp-1 text-xs text-fg-muted">{recipe.description}</p>
          ) : null}
        </div>
      ),
    },
    {
      key: 'product',
      header: 'Produto',
      cell: (recipe) =>
        recipe.productName ? (
          <span>
            {recipe.productName}
            {recipe.productStatus === 'ARCHIVED' ? (
              <span className="ml-1 text-xs text-fg-muted">(arquivado)</span>
            ) : null}
          </span>
        ) : (
          <span className="text-fg-muted">Sem produto</span>
        ),
    },
    {
      key: 'publication',
      header: 'Publicação',
      cell: (recipe) => (
        <PublicationBadge
          currentVersion={recipe.currentVersion}
          hasUnpublishedChanges={recipe.hasUnpublishedChanges}
        />
      ),
    },
    {
      key: 'items',
      header: 'Itens no rascunho',
      cell: (recipe) => <span className="font-mono text-sm">{recipe.draftItemCount}</span>,
    },
    { key: 'updated', header: 'Atualizada', cell: (recipe) => formatWhen(recipe.updatedAt) },
    {
      key: 'status',
      header: 'Status',
      cell: (recipe) => <CatalogStatusBadge status={recipe.status} />,
    },
  ]

  const state = recipes.state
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
  const label = (total: number) => (total === 1 ? 'ficha técnica' : 'fichas técnicas')

  return (
    <main className="px-4 pt-6 pb-16 sm:px-8">
      <PageContainer>
        <Breadcrumb
          items={[
            { label: 'Workspace' },
            { label: 'Management' },
            { label: 'Fichas técnicas', current: true },
          ]}
        />
        <PageHeader
          eyebrow="Management · Produção"
          title="Fichas técnicas"
          description="Receitas da organização com rendimento, ingredientes e preparo. Cada publicação gera uma versão imutável. Sem custo nem preço nesta tela."
          actions={
            canManage ? (
              <Link
                to="/app/management/recipes/new"
                className="brasea-halo-focus inline-flex min-h-11 items-center gap-2 rounded-full bg-primary px-5 text-sm font-semibold text-on-primary"
              >
                <Plus aria-hidden="true" size={18} />
                Nova ficha técnica
              </Link>
            ) : null
          }
        />
        <ManagementSections />
        {!canManage ? (
          <p className="m-0 text-sm text-fg-muted" role="note">
            Consulta somente leitura. A gestão de fichas técnicas exige a permissão recipes.manage.
          </p>
        ) : null}
        <section
          aria-label="Indicadores de fichas técnicas"
          className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3 2xl:grid-cols-6"
        >
          <MetricCard
            icon={<BookOpen size={18} />}
            label="Fichas ativas"
            {...metric(totals?.activeRecipes)}
          />
          <MetricCard
            icon={<CheckCircle2 size={18} />}
            label="Com versão publicada"
            {...metric(totals?.publishedRecipes)}
          />
          <MetricCard
            icon={<FilePen size={18} />}
            label="Rascunhos não publicados"
            {...metric(totals?.unpublishedChanges)}
          />
          <MetricCard
            icon={<Link2Off size={18} />}
            label="Ativas sem produto"
            {...metric(totals?.activeWithoutProduct)}
          />
          <MetricCard
            icon={<PackageX size={18} />}
            label="Produtos sem ficha"
            {...metric(totals?.activeProductsWithoutRecipe)}
          />
          <MetricCard
            icon={<Archive size={18} />}
            label="Arquivadas"
            {...metric(totals?.archivedRecipes)}
          />
        </section>
        <FilterBar label="Filtros de fichas técnicas">
          <div className="grid w-full gap-3 sm:grid-cols-2 xl:grid-cols-[minmax(14rem,1.6fr)_repeat(3,minmax(9rem,1fr))_auto]">
            <SearchInput
              label="Buscar por nome"
              value={searchInput}
              maxLength={100}
              onChange={(event) => setSearchInput(event.target.value)}
            />
            <Select
              label="Status"
              value={status}
              onChange={(event) => {
                setStatus(event.target.value as StatusFilter)
                setPage(0)
              }}
            >
              <option value="ACTIVE">Ativas</option>
              <option value="ARCHIVED">Arquivadas</option>
              <option value="ALL">Todas</option>
            </Select>
            <Select
              label="Produto"
              value={product}
              onChange={(event) => {
                setProduct(event.target.value as ProductLink)
                setPage(0)
              }}
            >
              <option value="">Com ou sem produto</option>
              <option value="LINKED">Vinculadas a produto</option>
              <option value="UNLINKED">Sem produto</option>
            </Select>
            <Select
              label="Ordenar por"
              value={sort}
              onChange={(event) => {
                setSort(event.target.value as RecipeSort)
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
        {productId ? (
          <p className="m-0 text-sm text-fg-muted" role="status">
            Mostrando a ficha vinculada ao produto escolhido.
          </p>
        ) : null}
        <section
          aria-label="Fichas técnicas"
          aria-busy={state.status === 'loading'}
          className="brasea-card p-3 sm:p-5"
        >
          {state.status === 'failed' ? (
            <RecipeError failure={state.failure} onRetry={recipes.reload} />
          ) : shown === null ? (
            <div aria-label="Carregando fichas técnicas" className="grid gap-3">
              <Skeleton className="h-10 w-full" />
              <Skeleton className="h-10 w-full" />
              <Skeleton className="h-10 w-full" />
            </div>
          ) : shown.length === 0 ? (
            <EmptyState
              title={
                dirty ? 'Nenhuma ficha corresponde aos filtros' : 'Nenhuma ficha técnica ainda'
              }
              description={
                dirty
                  ? 'Ajuste a busca ou limpe os filtros.'
                  : canManage
                    ? 'Crie a primeira ficha com rendimento, ingredientes e preparo.'
                    : 'A organização ainda não tem fichas técnicas.'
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
                caption="Fichas técnicas da organização"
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
      </PageContainer>
    </main>
  )
}
