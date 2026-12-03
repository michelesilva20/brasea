import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { Archive, Pencil, Plus, RotateCcw } from 'lucide-react'
import {
  Breadcrumb,
  Button,
  ConfirmDialog,
  EmptyState,
  FilterBar,
  MotionReveal,
  PageContainer,
  PageHeader,
  Pagination,
  SearchInput,
  Select,
  Skeleton,
  useToast,
} from '@brasea/ui'
import type { StatusFilter } from '../../api.ts'
import { ManagementSections } from '../../components/ManagementNav.tsx'
import { scopeKey, useManagementScope, useRemote } from '../../useCatalog.ts'
import {
  changeIngredientCategoryStatus,
  ingredientFailureMessage,
  listIngredientCategories,
  type IngredientCategory,
} from '../ingredients-api.ts'
import { IngredientCategoryFormModal } from '../components/IngredientCategoryFormModal.tsx'
import { IngredientCategoryCard, IngredientError } from '../components/IngredientParts.tsx'

const PAGE_SIZE = 12

export function IngredientCategoriesPage() {
  const { scope, canManage } = useManagementScope('ingredients.read', 'ingredients.manage')
  const toast = useToast()
  const [searchInput, setSearchInput] = useState('')
  const [search, setSearch] = useState('')
  const [status, setStatus] = useState<StatusFilter>('ALL')
  const [page, setPage] = useState(0)
  const [editing, setEditing] = useState<IngredientCategory | 'new' | null>(null)
  const [confirming, setConfirming] = useState<{
    category: IngredientCategory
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

  const query = { page, size: PAGE_SIZE, search, status }
  const categories = useRemote(
    scopeKey(scope, 'ingredient-categories', JSON.stringify(query), version),
    (signal) => listIngredientCategories(scope!, query, signal),
  )
  const state = categories.state
  const shown =
    state.status === 'ready'
      ? state.data.items
      : state.status === 'loading'
        ? (state.previous?.items ?? null)
        : null
  const data = state.status === 'ready' ? state.data : null

  async function changeStatus() {
    if (!confirming || !scope || busy) return
    setBusy(true)
    const result = await changeIngredientCategoryStatus(
      scope,
      confirming.category,
      confirming.action,
    )
    setBusy(false)
    setConfirming(null)
    setVersion((value) => value + 1)
    if (!result.ok) {
      toast.push({
        variant: 'error',
        title: 'Nada foi alterado',
        description: ingredientFailureMessage(result.failure),
      })
      return
    }
    toast.push({
      variant: 'success',
      title: confirming.action === 'archive' ? 'Categoria arquivada' : 'Categoria reativada',
      description: result.body.name,
    })
  }

  function actions(category: IngredientCategory) {
    if (!canManage) return null
    return (
      <div className="flex flex-wrap gap-2">
        {category.status === 'ACTIVE' ? (
          <>
            <Button
              variant="secondary"
              leftIcon={<Pencil aria-hidden="true" size={16} />}
              aria-label={`Editar ${category.name}`}
              onClick={() => setEditing(category)}
            >
              Editar
            </Button>
            <Button
              variant="ghost"
              leftIcon={<Archive aria-hidden="true" size={16} />}
              aria-label={`Arquivar ${category.name}`}
              onClick={() => setConfirming({ category, action: 'archive' })}
            >
              Arquivar
            </Button>
          </>
        ) : (
          <Button
            variant="secondary"
            leftIcon={<RotateCcw aria-hidden="true" size={16} />}
            aria-label={`Reativar ${category.name}`}
            onClick={() => setConfirming({ category, action: 'reactivate' })}
          >
            Reativar
          </Button>
        )}
      </div>
    )
  }

  const inUse = confirming?.action === 'archive' && confirming.category.activeIngredientCount > 0

  return (
    <main className="px-4 pt-6 pb-16 sm:px-8">
      <PageContainer>
        <Breadcrumb
          items={[
            { label: 'Workspace' },
            { label: 'Management' },
            { label: 'Categorias de ingrediente', current: true },
          ]}
        />
        <PageHeader
          eyebrow="Management · Insumos"
          title="Categorias de ingrediente"
          description="Organização dos insumos, independente das categorias de produto. Uma categoria com ingredientes ativos não é arquivada."
          actions={
            <div className="flex flex-wrap items-center gap-3">
              <Link
                to="/app/management/ingredients"
                className="brasea-halo-focus inline-flex min-h-11 items-center rounded-full px-3 text-sm font-medium text-primary"
              >
                Ver ingredientes
              </Link>
              {canManage ? (
                <Button
                  leftIcon={<Plus aria-hidden="true" size={18} />}
                  onClick={() => setEditing('new')}
                >
                  Nova categoria
                </Button>
              ) : null}
            </div>
          }
        />
        <ManagementSections />
        <FilterBar label="Filtros de categorias de ingrediente">
          <div className="grid w-full gap-3 sm:grid-cols-[minmax(14rem,2fr)_minmax(9rem,1fr)]">
            <SearchInput
              label="Buscar categoria"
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
              <option value="ALL">Todas</option>
              <option value="ACTIVE">Ativas</option>
              <option value="ARCHIVED">Arquivadas</option>
            </Select>
          </div>
        </FilterBar>
        <section aria-label="Categorias de ingrediente" aria-busy={state.status === 'loading'}>
          {state.status === 'failed' ? (
            <div className="brasea-card p-4">
              <IngredientError failure={state.failure} onRetry={categories.reload} />
            </div>
          ) : shown === null ? (
            <div
              aria-label="Carregando categorias de ingrediente"
              className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3"
            >
              <Skeleton className="h-40 w-full" />
              <Skeleton className="h-40 w-full" />
              <Skeleton className="h-40 w-full" />
            </div>
          ) : shown.length === 0 ? (
            <div className="brasea-card">
              <EmptyState
                title={
                  search || status !== 'ALL'
                    ? 'Nenhuma categoria corresponde aos filtros'
                    : 'Nenhuma categoria de ingrediente ainda'
                }
                description={
                  canManage
                    ? 'Crie categorias para organizar os ingredientes.'
                    : 'Os ingredientes ainda não têm categorias.'
                }
                action={
                  canManage ? (
                    <Button onClick={() => setEditing('new')}>Nova categoria</Button>
                  ) : undefined
                }
              />
            </div>
          ) : (
            <ul className="m-0 grid list-none gap-4 p-0 sm:grid-cols-2 xl:grid-cols-3">
              {shown.map((category, index) => (
                <li key={category.id}>
                  <MotionReveal delay={Math.min(index, 8) * 50} className="h-full">
                    <IngredientCategoryCard category={category} actions={actions(category)} />
                  </MotionReveal>
                </li>
              ))}
            </ul>
          )}
          {data && data.totalPages > 1 ? (
            <div className="mt-4 flex justify-end">
              <Pagination
                page={data.page + 1}
                pages={data.totalPages}
                onPage={(next) => setPage(next - 1)}
              />
            </div>
          ) : null}
        </section>
      </PageContainer>
      {editing && scope ? (
        <IngredientCategoryFormModal
          scope={scope}
          category={editing === 'new' ? null : editing}
          onClose={() => setEditing(null)}
          onSaved={(category, created) => {
            setEditing(null)
            setVersion((value) => value + 1)
            toast.push({
              variant: 'success',
              title: created ? 'Categoria criada' : 'Categoria atualizada',
              description: category.name,
            })
          }}
        />
      ) : null}
      <ConfirmDialog
        open={confirming !== null}
        title={confirming?.action === 'archive' ? 'Arquivar categoria' : 'Reativar categoria'}
        description={
          inUse
            ? `${confirming.category.name} tem ${confirming.category.activeIngredientCount} ingrediente(s) ativo(s). Arquive ou mova esses ingredientes antes; a categoria não será arquivada agora.`
            : confirming?.action === 'archive'
              ? `${confirming.category.name} deixa de receber ingredientes e pode ser reativada. Nada é excluído.`
              : `${confirming?.category.name ?? ''} volta a receber ingredientes.`
        }
        confirmLabel={
          inUse ? 'Entendi' : confirming?.action === 'archive' ? 'Arquivar' : 'Reativar'
        }
        loading={busy}
        onClose={() => setConfirming(null)}
        onConfirm={() => (inUse ? setConfirming(null) : void changeStatus())}
      />
    </main>
  )
}
