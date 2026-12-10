import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router'
import { X } from 'lucide-react'
import {
  Breadcrumb,
  Button,
  DataTable,
  EmptyState,
  FilterBar,
  MotionReveal,
  PageContainer,
  PageHeader,
  Pagination,
  SearchInput,
  Select,
  Skeleton,
  type DataColumn,
} from '@brasea/ui'
import { useBusiness } from '../../../organization/BusinessProvider.tsx'
import { ManagementSections } from '../../components/ManagementNav.tsx'
import { yieldLabel } from '../../recipes/recipe-form.ts'
import { scopeKey, useManagementScope, useRemote } from '../../useCatalog.ts'
import { CostError, CostTabs, CoverageBadge, Money } from '../components/CostParts.tsx'
import { formatPercent } from '../cost-format.ts'
import {
  listRecipeCosts,
  type CoverageFilter,
  type RecipeCostLine,
  type RecipeCostSort,
} from '../costs-api.ts'

const PAGE_SIZE = 12

/**
 * Custo das receitas publicadas (ENG-018), calculado no servidor com os custos atuais. Sem
 * custo de algum ingrediente a receita fica incompleta e não mostra nenhum valor.
 */
export function RecipeCostsPage() {
  const { scope } = useManagementScope('costs.read', 'costs.manage')
  const canOpenRecipe = useBusiness().can('recipes.read')
  const [searchInput, setSearchInput] = useState('')
  const [search, setSearch] = useState('')
  const [coverage, setCoverage] = useState<CoverageFilter>('ALL')
  const [sort, setSort] = useState<RecipeCostSort>('name,asc')
  const [page, setPage] = useState(0)

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setSearch(searchInput.trim())
      setPage(0)
    }, 300)
    return () => window.clearTimeout(timer)
  }, [searchInput])

  const query = useMemo(
    () => ({ page, size: PAGE_SIZE, search, coverage, sort }),
    [page, search, coverage, sort],
  )
  const costs = useRemote(scopeKey(scope, 'recipe-costs', JSON.stringify(query)), (signal) =>
    listRecipeCosts(scope!, query, signal),
  )
  const dirty = Boolean(searchInput || coverage !== 'ALL' || sort !== 'name,asc')

  function clearFilters() {
    setSearchInput('')
    setSearch('')
    setCoverage('ALL')
    setSort('name,asc')
    setPage(0)
  }

  const columns: DataColumn<RecipeCostLine>[] = [
    {
      key: 'name',
      header: 'Receita',
      cell: (row) => (
        <div className="min-w-[12rem]">
          {canOpenRecipe ? (
            <Link
              to={`/app/management/recipes/${row.recipeId}`}
              className="brasea-halo-focus rounded font-medium text-fg hover:text-primary"
            >
              {row.recipeName}
            </Link>
          ) : (
            <span className="font-medium">{row.recipeName}</span>
          )}
          <p className="m-0 text-xs text-fg-muted">
            {row.productName ?? 'Sem produto'} · v{row.versionNumber}
          </p>
        </div>
      ),
    },
    {
      key: 'coverage',
      header: 'Cobertura',
      cell: (row) => <CoverageBadge coverage={row.coverage} missing={row.missingItems} />,
    },
    {
      key: 'total',
      header: 'Custo total',
      cell: (row) => (row.total !== null ? <Money value={row.total} /> : '—'),
    },
    {
      key: 'unit',
      header: 'Por rendimento',
      cell: (row) =>
        row.costPerYieldUnit !== null && row.yield ? (
          <span className="whitespace-nowrap">
            <Money value={row.costPerYieldUnit} /> / {yieldLabel(row.yield.unit)}
          </span>
        ) : (
          '—'
        ),
    },
    {
      key: 'price',
      header: 'Preço',
      cell: (row) => (row.priceComparison ? <Money value={row.priceComparison.price} /> : '—'),
    },
    {
      key: 'percent',
      header: 'Custo sobre o preço',
      cell: (row) => (row.priceComparison ? formatPercent(row.priceComparison.costPercent) : '—'),
    },
    {
      key: 'margin',
      header: 'Margem bruta',
      cell: (row) =>
        row.priceComparison ? <Money value={row.priceComparison.grossMargin} /> : '—',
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

  return (
    <main className="px-4 pt-6 pb-16 sm:px-8">
      <PageContainer>
        <Breadcrumb
          items={[
            { label: 'Workspace' },
            { label: 'Management' },
            { label: 'Custos' },
            { label: 'Receitas', current: true },
          ]}
        />
        <PageHeader
          eyebrow="Management · Custos"
          title="Custo das receitas"
          description="Versões publicadas, com o custo atual de cada ingrediente. Cada venda do produto equivale a uma porção ou unidade da receita."
        />
        <ManagementSections />
        <CostTabs />
        <FilterBar label="Filtros de custo das receitas">
          <div className="grid w-full gap-3 sm:grid-cols-2 xl:grid-cols-[minmax(14rem,1.6fr)_repeat(2,minmax(9rem,1fr))_auto]">
            <SearchInput
              label="Buscar por receita ou produto"
              value={searchInput}
              maxLength={100}
              onChange={(event) => setSearchInput(event.target.value)}
            />
            <Select
              label="Cobertura"
              value={coverage}
              onChange={(event) => {
                setCoverage(event.target.value as CoverageFilter)
                setPage(0)
              }}
            >
              <option value="ALL">Completas e incompletas</option>
              <option value="COMPLETE">Completas</option>
              <option value="INCOMPLETE">Incompletas</option>
            </Select>
            <Select
              label="Ordenar por"
              value={sort}
              onChange={(event) => {
                setSort(event.target.value as RecipeCostSort)
                setPage(0)
              }}
            >
              <option value="name,asc">Nome (A–Z)</option>
              <option value="name,desc">Nome (Z–A)</option>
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
          aria-label="Custo das receitas"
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
                dirty
                  ? 'Nenhuma receita corresponde aos filtros'
                  : 'Nenhuma receita publicada ainda'
              }
              description={
                dirty
                  ? 'Ajuste a busca ou limpe os filtros.'
                  : 'Publique uma versão da ficha técnica para ver o custo aqui.'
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
                caption="Custo das receitas publicadas"
                columns={columns}
                rows={shown}
                getRowKey={(row) => row.recipeId}
              />
            </MotionReveal>
          )}
          {data && data.totalElements > 0 ? (
            <div className="mt-4 flex flex-wrap items-center justify-between gap-3">
              <p className="m-0 text-sm text-fg-muted">
                {data.totalElements} {data.totalElements === 1 ? 'receita' : 'receitas'}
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
      </PageContainer>
    </main>
  )
}
