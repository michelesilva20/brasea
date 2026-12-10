import { useMemo, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { Archive, ArrowLeft, History, RotateCcw, Save, Send } from 'lucide-react'
import {
  Breadcrumb,
  Button,
  ConfirmDialog,
  Input,
  Modal,
  PageContainer,
  PageHeader,
  RecipeEditor,
  SectionCard,
  Select,
  Skeleton,
  Textarea,
  useToast,
  type RecipeEditorErrors,
  type RecipeEditorValue,
} from '@brasea/ui'
import type { ManagementScope, PageOf } from '../../api.ts'
import { listProducts, type Product } from '../../catalog-api.ts'
import { CatalogStatusBadge } from '../../components/CatalogParts.tsx'
import { ManagementSections } from '../../components/ManagementNav.tsx'
import { useBusiness } from '../../../organization/BusinessProvider.tsx'
import { RecipeCostPanel } from '../../costs/components/RecipeCostPanel.tsx'
import { listIngredients, type Ingredient } from '../../ingredients/ingredients-api.ts'
import { newIdempotencyKey, scopeKey, useManagementScope, useRemote } from '../../useCatalog.ts'
import {
  changeRecipeStatus,
  createRecipe,
  getRecipe,
  getRecipeVersion,
  listRecipeVersions,
  publishRecipeVersion,
  recipeFailureMessage,
  saveRecipeDraft,
  updateRecipe,
  type Recipe,
  type RecipeHeaderDraft,
} from '../recipes-api.ts'
import {
  YIELD_UNITS,
  checkEditor,
  displayQuantity,
  editorIngredients,
  rowKey,
  sameDraft,
  toContentWrite,
  toEditorValue,
  yieldLabel,
} from '../recipe-form.ts'
import { PublicationBadge, RecipeError, formatWhen } from '../components/RecipeParts.tsx'

const EMPTY_VALUE: RecipeEditorValue = {
  yieldQuantity: '',
  yieldUnit: '',
  items: [],
  steps: [],
  notes: '',
}

/** Todos os ingredientes ativos, página a página (até 1000), para o seletor do editor. */
async function loadActiveIngredients(scope: ManagementScope, signal: AbortSignal) {
  const all: Ingredient[] = []
  for (let page = 0; page < 10; page += 1) {
    const result = await listIngredients(
      scope,
      {
        page,
        size: 100,
        search: '',
        categoryId: '',
        dimension: '',
        baseUnit: '',
        status: 'ACTIVE',
        sort: 'name,asc',
      },
      signal,
    )
    if (!result.ok) return result
    all.push(...result.body.items)
    if (page + 1 >= result.body.totalPages) break
  }
  const body: PageOf<Ingredient> = {
    items: all,
    page: 0,
    size: all.length,
    totalElements: all.length,
    totalPages: 1,
  }
  return { ok: true as const, body }
}

function HeaderFields({
  value,
  onChange,
  products,
  canPickProduct,
  currentProduct,
  errors,
}: {
  value: RecipeHeaderDraft
  onChange: (value: RecipeHeaderDraft) => void
  products: Product[]
  canPickProduct: boolean
  currentProduct: { id: string; name: string } | null
  errors: { name?: string | undefined }
}) {
  const options =
    currentProduct && !products.some((product) => product.id === currentProduct.id)
      ? [{ id: currentProduct.id, name: currentProduct.name }, ...products]
      : products
  return (
    <div className="grid gap-4 lg:grid-cols-2">
      <Input
        label="Nome da ficha"
        required
        maxLength={120}
        value={value.name}
        onChange={(event) => onChange({ ...value, name: event.target.value })}
        errorMessage={errors.name}
      />
      {canPickProduct ? (
        <Select
          label="Produto do catálogo"
          showOptional
          value={value.productId ?? ''}
          onChange={(event) => onChange({ ...value, productId: event.target.value || null })}
          helperText="Cada produto tem no máximo uma ficha ativa."
        >
          <option value="">Sem produto</option>
          {options.map((product) => (
            <option key={product.id} value={product.id}>
              {product.name}
            </option>
          ))}
        </Select>
      ) : (
        <p className="m-0 self-center text-sm text-fg-muted">
          O vínculo com produto exige acesso ao catálogo.
        </p>
      )}
      <Textarea
        label="Descrição"
        showOptional
        maxLength={500}
        className="lg:col-span-2"
        value={value.description ?? ''}
        onChange={(event) => onChange({ ...value, description: event.target.value || null })}
      />
    </div>
  )
}

function nameIssue(name: string) {
  const length = name.trim().length
  if (length < 2) return 'Use pelo menos 2 caracteres.'
  if (length > 120) return 'Use no máximo 120 caracteres.'
  return undefined
}

/**
 * Editor de ficha técnica (ENG-017, MGT-009), padrão Structured Editor. Cabeçalho,
 * rascunho editável e versões publicadas imutáveis. Sem `recipes.manage`, tudo é leitura.
 */
export function RecipeEditorPage() {
  const { recipeId } = useParams()
  return recipeId ? <ExistingRecipe key={recipeId} recipeId={recipeId} /> : <NewRecipe />
}

function useProducts(scope: ManagementScope | null, enabled: boolean) {
  const products = useRemote(enabled ? scopeKey(scope, 'recipe-products') : null, (signal) =>
    listProducts(
      scope!,
      { page: 0, size: 100, search: '', categoryId: '', status: 'ACTIVE', sort: 'name,asc' },
      signal,
    ),
  )
  return products.state.status === 'ready' ? products.state.data.items : []
}

function NewRecipe() {
  const { scope, canManage } = useManagementScope('recipes.read', 'recipes.manage')
  const { can } = useBusiness()
  const canPickProduct = can('catalog.read')
  const products = useProducts(scope, canManage && canPickProduct)
  const navigate = useNavigate()
  const toast = useToast()
  const [header, setHeader] = useState<RecipeHeaderDraft>({
    name: '',
    description: null,
    productId: null,
  })
  const [touched, setTouched] = useState(false)
  const [busy, setBusy] = useState(false)
  const [failure, setFailure] = useState<string | null>(null)
  const idempotency = useRef(newIdempotencyKey())

  async function submit() {
    setTouched(true)
    if (!scope || busy || nameIssue(header.name)) return
    setBusy(true)
    setFailure(null)
    const result = await createRecipe(
      scope,
      {
        name: header.name.trim(),
        description: header.description?.trim() || null,
        productId: header.productId,
      },
      idempotency.current,
    )
    setBusy(false)
    if (!result.ok) {
      setFailure(recipeFailureMessage(result.failure))
      if (result.failure.kind === 'conflict') idempotency.current = newIdempotencyKey()
      return
    }
    toast.push({ variant: 'success', title: 'Ficha técnica criada', description: result.body.name })
    void navigate(`/app/management/recipes/${result.body.id}`, { replace: true })
  }

  return (
    <main className="px-4 pt-6 pb-16 sm:px-8">
      <PageContainer>
        <Breadcrumb
          items={[
            { label: 'Workspace' },
            { label: 'Management' },
            { label: 'Fichas técnicas' },
            { label: 'Nova ficha', current: true },
          ]}
        />
        <PageHeader
          eyebrow="Management · Produção"
          title="Nova ficha técnica"
          description="Comece pelo nome e, se quiser, pelo produto. Rendimento, ingredientes e preparo vêm em seguida, no rascunho."
        />
        <ManagementSections />
        {!canManage ? (
          <RecipeError failure={{ kind: 'denied', code: '' }} onRetry={() => undefined} />
        ) : (
          <SectionCard title="Dados da ficha">
            <form
              noValidate
              className="flex flex-col gap-5"
              onSubmit={(event) => {
                event.preventDefault()
                void submit()
              }}
            >
              <HeaderFields
                value={header}
                onChange={setHeader}
                products={products}
                canPickProduct={canPickProduct}
                currentProduct={null}
                errors={{ name: touched ? nameIssue(header.name) : undefined }}
              />
              {failure ? (
                <p className="m-0 text-sm font-medium text-danger" role="alert">
                  {failure}
                </p>
              ) : null}
              <div className="flex flex-wrap justify-end gap-3">
                <Link
                  to="/app/management/recipes"
                  className="brasea-halo-focus inline-flex min-h-11 items-center rounded-full px-4 text-sm font-medium text-fg-muted"
                >
                  Cancelar
                </Link>
                <Button type="submit" loading={busy}>
                  Criar ficha
                </Button>
              </div>
            </form>
          </SectionCard>
        )}
      </PageContainer>
    </main>
  )
}

function ExistingRecipe({ recipeId }: { recipeId: string }) {
  const { scope, canManage } = useManagementScope('recipes.read', 'recipes.manage')
  const { can } = useBusiness()
  const canPickProduct = can('catalog.read')
  const toast = useToast()
  const [reload, setReload] = useState(0)
  const loaded = useRemote(scopeKey(scope, 'recipe', recipeId, reload), (signal) =>
    getRecipe(scope!, recipeId, signal),
  )
  const recipe = loaded.state.status === 'ready' ? loaded.state.data : null
  const editable = canManage && recipe?.status === 'ACTIVE'
  const ingredientsRemote = useRemote(
    editable ? scopeKey(scope, 'recipe-ingredients') : null,
    (signal) => loadActiveIngredients(scope!, signal),
  )
  const products = useProducts(scope, Boolean(editable) && canPickProduct)
  const versions = useRemote(scopeKey(scope, 'recipe-versions', recipeId, reload), (signal) =>
    listRecipeVersions(scope!, recipeId, 0, signal),
  )

  const [value, setValue] = useState<RecipeEditorValue>(EMPTY_VALUE)
  const [header, setHeader] = useState<RecipeHeaderDraft>({
    name: '',
    description: null,
    productId: null,
  })
  const [syncedVersion, setSyncedVersion] = useState<number | null>(null)
  const [errors, setErrors] = useState<RecipeEditorErrors>({})
  const [busy, setBusy] = useState<'header' | 'draft' | 'publish' | 'status' | null>(null)
  const [confirm, setConfirm] = useState<'publish' | 'archive' | 'restore' | null>(null)
  const [viewing, setViewing] = useState<number | null>(null)
  const publishKey = useRef<string | null>(null)

  // Ao chegar uma versão nova da ficha, a tela volta ao estado salvo no servidor.
  if (recipe && recipe.version !== syncedVersion) {
    setSyncedVersion(recipe.version)
    setValue(toEditorValue(recipe.draft))
    setHeader({
      name: recipe.name,
      description: recipe.description,
      productId: recipe.productId,
    })
    setErrors({})
  }

  const loadedIngredients =
    ingredientsRemote.state.status === 'ready' ? ingredientsRemote.state.data.items : null
  const activeIngredients = useMemo(() => loadedIngredients ?? [], [loadedIngredients])
  const options = useMemo(
    () => editorIngredients(editable ? activeIngredients : [], recipe?.draft.items ?? []),
    [editable, activeIngredients, recipe],
  )
  const dimensions = useMemo(() => {
    const map = new Map<string, Ingredient['measurementDimension']>()
    for (const ingredient of activeIngredients)
      map.set(ingredient.id, ingredient.measurementDimension)
    for (const item of recipe?.draft.items ?? [])
      map.set(item.ingredientId, item.measurementDimension)
    return map
  }, [activeIngredients, recipe])

  const draftChanged = recipe ? !sameDraft(value, recipe.draft) : false
  const headerChanged = recipe
    ? header.name.trim() !== recipe.name ||
      (header.description?.trim() || null) !== recipe.description ||
      header.productId !== recipe.productId
    : false

  function failed(title: string, failure: Parameters<typeof recipeFailureMessage>[0]) {
    toast.push({ variant: 'error', title, description: recipeFailureMessage(failure) })
    if (failure.kind === 'version') setReload((tick) => tick + 1)
  }

  async function saveHeader(current: Recipe) {
    if (!scope || busy || nameIssue(header.name)) return
    const changes: Partial<RecipeHeaderDraft> = {}
    if (header.name.trim() !== current.name) changes.name = header.name.trim()
    const description = header.description?.trim() || null
    if (description !== current.description) changes.description = description
    if (header.productId !== current.productId) changes.productId = header.productId
    if (Object.keys(changes).length === 0) return
    setBusy('header')
    const result = await updateRecipe(scope, current, changes)
    setBusy(null)
    if (!result.ok) return failed('Dados não salvos', result.failure)
    toast.push({
      variant: 'success',
      title: 'Dados da ficha salvos',
      description: result.body.name,
    })
    setReload((tick) => tick + 1)
  }

  async function saveDraft(current: Recipe) {
    if (!scope || busy) return
    const check = checkEditor(value, options, dimensions)
    setErrors(check.errors)
    if (!check.valid) return
    setBusy('draft')
    const result = await saveRecipeDraft(scope, current, toContentWrite(value))
    setBusy(null)
    if (!result.ok) return failed('Rascunho não salvo', result.failure)
    toast.push({ variant: 'success', title: 'Rascunho salvo', description: result.body.name })
    setReload((tick) => tick + 1)
  }

  async function publish(current: Recipe) {
    if (!scope || busy) return
    publishKey.current ??= newIdempotencyKey()
    setBusy('publish')
    const result = await publishRecipeVersion(scope, current, publishKey.current)
    setBusy(null)
    setConfirm(null)
    publishKey.current = null
    if (!result.ok) return failed('Versão não publicada', result.failure)
    toast.push({
      variant: 'success',
      title: `Versão ${result.body.number} publicada`,
      description: current.name,
    })
    setReload((tick) => tick + 1)
  }

  async function changeStatus(current: Recipe, action: 'archive' | 'restore') {
    if (!scope || busy) return
    setBusy('status')
    const result = await changeRecipeStatus(scope, current, action)
    setBusy(null)
    setConfirm(null)
    if (!result.ok) return failed('Nada foi alterado', result.failure)
    toast.push({
      variant: 'success',
      title: action === 'archive' ? 'Ficha arquivada' : 'Ficha reativada',
      description: result.body.name,
    })
    setReload((tick) => tick + 1)
  }

  const state = loaded.state
  const versionItems = versions.state.status === 'ready' ? versions.state.data.items : null

  return (
    <main className="px-4 pt-6 pb-16 sm:px-8">
      <PageContainer>
        <Breadcrumb
          items={[
            { label: 'Workspace' },
            { label: 'Management' },
            { label: 'Fichas técnicas' },
            { label: recipe?.name ?? 'Ficha', current: true },
          ]}
        />
        <Link
          to="/app/management/recipes"
          className="brasea-halo-focus inline-flex w-fit items-center gap-2 rounded-full text-sm font-medium text-primary"
        >
          <ArrowLeft aria-hidden="true" size={16} />
          Voltar para as fichas
        </Link>
        {state.status === 'failed' ? (
          <RecipeError failure={state.failure} onRetry={loaded.reload} />
        ) : !recipe ? (
          <div aria-label="Carregando ficha técnica" className="grid gap-3">
            <Skeleton className="h-12 w-2/3" />
            <Skeleton className="h-40 w-full" />
          </div>
        ) : (
          <>
            <PageHeader
              eyebrow="Management · Ficha técnica"
              title={recipe.name}
              description={recipe.description ?? 'Sem descrição.'}
              actions={
                <div className="flex flex-wrap items-center gap-2">
                  <CatalogStatusBadge status={recipe.status} />
                  <PublicationBadge
                    currentVersion={recipe.currentVersion}
                    hasUnpublishedChanges={recipe.hasUnpublishedChanges}
                  />
                </div>
              }
            />
            <ManagementSections />
            {!canManage ? (
              <p className="m-0 text-sm text-fg-muted" role="note">
                Consulta somente leitura. Alterar fichas exige a permissão recipes.manage.
              </p>
            ) : recipe.status === 'ARCHIVED' ? (
              <p className="m-0 text-sm text-fg-muted" role="note">
                Ficha arquivada: o rascunho e os dados ficam só para consulta até a reativação.
              </p>
            ) : null}
            <SectionCard title="Dados da ficha">
              {editable ? (
                <form
                  noValidate
                  className="flex flex-col gap-5"
                  onSubmit={(event) => {
                    event.preventDefault()
                    void saveHeader(recipe)
                  }}
                >
                  <HeaderFields
                    value={header}
                    onChange={setHeader}
                    products={products}
                    canPickProduct={canPickProduct}
                    currentProduct={
                      recipe.productId && recipe.productName
                        ? { id: recipe.productId, name: recipe.productName }
                        : null
                    }
                    errors={{ name: nameIssue(header.name) }}
                  />
                  <div className="flex justify-end">
                    <Button
                      type="submit"
                      variant="outline"
                      disabled={!headerChanged}
                      loading={busy === 'header'}
                    >
                      Salvar dados
                    </Button>
                  </div>
                </form>
              ) : (
                <dl className="m-0 grid gap-3 text-sm sm:grid-cols-3">
                  <div>
                    <dt className="text-fg-muted">Produto</dt>
                    <dd className="m-0 font-medium">
                      {recipe.productName ?? 'Sem produto'}
                      {recipe.productStatus === 'ARCHIVED' ? ' (arquivado)' : ''}
                    </dd>
                  </div>
                  <div>
                    <dt className="text-fg-muted">Versão atual</dt>
                    <dd className="m-0 font-medium">
                      {recipe.currentVersion ? `v${recipe.currentVersion}` : 'Nenhuma'}
                    </dd>
                  </div>
                  <div>
                    <dt className="text-fg-muted">Publicada em</dt>
                    <dd className="m-0 font-medium">{formatWhen(recipe.publishedAt)}</dd>
                  </div>
                </dl>
              )}
            </SectionCard>
            <SectionCard title="Rascunho">
              {editable && ingredientsRemote.state.status === 'failed' ? (
                <p className="m-0 text-sm text-danger" role="alert">
                  Não foi possível carregar os ingredientes ativos. Tente recarregar a página.
                </p>
              ) : null}
              <RecipeEditor
                value={value}
                onChange={setValue}
                ingredients={options}
                yieldUnits={YIELD_UNITS.slice()}
                readOnly={!editable}
                errors={errors}
                newKey={rowKey}
              />
              {editable ? (
                <div className="flex flex-col gap-3 border-t border-line pt-4 sm:flex-row sm:items-center sm:justify-between">
                  <p className="m-0 text-sm text-fg-muted" role="status">
                    {draftChanged
                      ? 'Há alterações não salvas no rascunho.'
                      : recipe.hasUnpublishedChanges || recipe.currentVersion === null
                        ? 'Rascunho salvo, ainda não publicado.'
                        : 'O rascunho é igual à versão publicada.'}
                  </p>
                  <div className="flex flex-wrap gap-3">
                    <Button
                      variant="outline"
                      leftIcon={<Save aria-hidden="true" size={18} />}
                      disabled={!draftChanged}
                      loading={busy === 'draft'}
                      onClick={() => void saveDraft(recipe)}
                    >
                      Salvar rascunho
                    </Button>
                    <Button
                      leftIcon={<Send aria-hidden="true" size={18} />}
                      disabled={
                        draftChanged ||
                        !(recipe.hasUnpublishedChanges || recipe.currentVersion === null) ||
                        busy !== null
                      }
                      onClick={() => setConfirm('publish')}
                    >
                      Publicar versão
                    </Button>
                  </div>
                </div>
              ) : null}
            </SectionCard>
            {can('costs.read') ? (
              <RecipeCostPanel
                scope={scope}
                recipeId={recipe.id}
                recipeVersion={recipe.version}
                published={recipe.currentVersion !== null}
              />
            ) : null}
            <SectionCard title="Histórico de versões">
              {versions.state.status === 'failed' ? (
                <RecipeError failure={versions.state.failure} onRetry={versions.reload} />
              ) : versionItems === null ? (
                <Skeleton className="h-10 w-full" />
              ) : versionItems.length === 0 ? (
                <p className="m-0 text-sm text-fg-muted">Nenhuma versão publicada ainda.</p>
              ) : (
                <ol
                  className="m-0 flex list-none flex-col gap-2 p-0"
                  aria-label="Versões publicadas"
                >
                  {versionItems.map((entry) => (
                    <li
                      key={entry.number}
                      className="flex flex-wrap items-center justify-between gap-3 rounded-panels border border-line px-4 py-3"
                    >
                      <div className="flex flex-wrap items-center gap-3">
                        <History aria-hidden="true" size={16} className="text-fg-muted" />
                        <span className="font-semibold">v{entry.number}</span>
                        {entry.current ? (
                          <span className="text-xs font-medium text-success">atual</span>
                        ) : null}
                        <span className="text-sm text-fg-muted">
                          {formatWhen(entry.publishedAt)} · {entry.itemCount}{' '}
                          {entry.itemCount === 1 ? 'item' : 'itens'} · rende{' '}
                          {displayQuantity(entry.yield.quantity)} {yieldLabel(entry.yield.unit)}
                        </span>
                      </div>
                      <Button variant="ghost" onClick={() => setViewing(entry.number)}>
                        Ver versão {entry.number}
                      </Button>
                    </li>
                  ))}
                </ol>
              )}
            </SectionCard>
            {canManage ? (
              <div className="flex justify-end">
                {recipe.status === 'ACTIVE' ? (
                  <Button
                    variant="ghost"
                    leftIcon={<Archive aria-hidden="true" size={18} />}
                    onClick={() => setConfirm('archive')}
                  >
                    Arquivar ficha
                  </Button>
                ) : (
                  <Button
                    variant="outline"
                    leftIcon={<RotateCcw aria-hidden="true" size={18} />}
                    onClick={() => setConfirm('restore')}
                  >
                    Reativar ficha
                  </Button>
                )}
              </div>
            ) : null}
            <ConfirmDialog
              open={confirm === 'publish'}
              title="Publicar versão"
              description={`O rascunho vira a versão ${(recipe.currentVersion ?? 0) + 1} de ${recipe.name}. Versões publicadas não mudam depois; alterações futuras geram outra versão.`}
              confirmLabel="Publicar"
              loading={busy === 'publish'}
              onClose={() => setConfirm(null)}
              onConfirm={() => void publish(recipe)}
            />
            <ConfirmDialog
              open={confirm === 'archive' || confirm === 'restore'}
              title={confirm === 'archive' ? 'Arquivar ficha' : 'Reativar ficha'}
              description={
                confirm === 'archive'
                  ? `${recipe.name} sai da lista de ativas. As versões publicadas continuam consultáveis e nada é excluído.`
                  : `${recipe.name} volta para a lista de ativas. Se tiver produto, ele precisa estar ativo e sem outra ficha ativa.`
              }
              confirmLabel={confirm === 'archive' ? 'Arquivar' : 'Reativar'}
              loading={busy === 'status'}
              onClose={() => setConfirm(null)}
              onConfirm={() =>
                void changeStatus(recipe, confirm === 'archive' ? 'archive' : 'restore')
              }
            />
            {viewing !== null && scope ? (
              <VersionModal
                scope={scope}
                recipeId={recipe.id}
                number={viewing}
                onClose={() => setViewing(null)}
              />
            ) : null}
          </>
        )}
      </PageContainer>
    </main>
  )
}

function VersionModal({
  scope,
  recipeId,
  number,
  onClose,
}: {
  scope: ManagementScope
  recipeId: string
  number: number
  onClose: () => void
}) {
  const version = useRemote(scopeKey(scope, 'recipe-version', recipeId, number), (signal) =>
    getRecipeVersion(scope, recipeId, number, signal),
  )
  const state = version.state
  return (
    <Modal
      open
      onClose={onClose}
      title={`Versão ${number}`}
      description="Versão publicada, somente leitura."
      size="lg"
    >
      {state.status === 'failed' ? (
        <RecipeError failure={state.failure} onRetry={version.reload} />
      ) : state.status !== 'ready' ? (
        <Skeleton className="h-40 w-full" />
      ) : (
        <div className="flex flex-col gap-4">
          <p className="m-0 text-sm text-fg-muted">
            Publicada em {formatWhen(state.data.publishedAt)}
            {state.data.current ? ' · versão atual' : ''}
          </p>
          <RecipeEditor
            value={toEditorValue(state.data.content)}
            onChange={() => undefined}
            ingredients={editorIngredients([], state.data.content.items)}
            yieldUnits={YIELD_UNITS.slice()}
            newKey={rowKey}
            readOnly
          />
        </div>
      )}
    </Modal>
  )
}
