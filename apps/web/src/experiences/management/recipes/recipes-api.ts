import {
  request,
  scopedPath,
  type ManagementFailure,
  type ManagementScope,
  type PageOf,
  type RecordStatus,
  type StatusFilter,
} from '../api.ts'
import type { MeasurementDimension, MeasurementUnit } from '../ingredients/measurement.ts'

/**
 * Cliente tipado de fichas técnicas (contrato `contracts/openapi/recipes.v1.yaml`).
 * Quantidades sempre como texto decimal; nenhum custo, preço ou consumo de estoque.
 */

export type YieldUnit = 'PORTION' | 'G' | 'KG' | 'ML' | 'L' | 'UNIT'
export type RecipeYield = { quantity: string; unit: YieldUnit }

export type RecipeItem = {
  ingredientId: string
  ingredientName: string
  ingredientStatus: RecordStatus
  measurementDimension: MeasurementDimension
  quantity: string
  unit: MeasurementUnit
  canonicalQuantity: string
  canonicalUnit: 'G' | 'ML' | 'UNIT'
}

export type RecipeContent = {
  yield: RecipeYield | null
  items: RecipeItem[]
  steps: string[]
  notes: string | null
}

type RecipeHeader = {
  id: string
  organizationId: string
  name: string
  description: string | null
  productId: string | null
  productName: string | null
  productStatus: RecordStatus | null
  status: RecordStatus
  currentVersion: number | null
  publishedAt: string | null
  hasUnpublishedChanges: boolean
  createdAt: string
  updatedAt: string
  version: number
}

export type Recipe = RecipeHeader & { draft: RecipeContent }
export type RecipeListItem = RecipeHeader & { draftItemCount: number }

export type RecipeVersion = {
  recipeId: string
  number: number
  current: boolean
  publishedAt: string
  publishedByProfileId: string
  content: RecipeContent
}

export type RecipeVersionListItem = {
  number: number
  current: boolean
  publishedAt: string
  publishedByProfileId: string
  itemCount: number
  yield: RecipeYield
}

export type RecipeSummary = {
  activeRecipes: number
  archivedRecipes: number
  publishedRecipes: number
  activeWithoutProduct: number
  activeProductsWithoutRecipe: number
  unpublishedChanges: number
}

export type RecipeSort = 'name,asc' | 'name,desc' | 'updatedAt,desc' | 'createdAt,desc'
export type ProductLink = '' | 'LINKED' | 'UNLINKED'

export type RecipeQuery = {
  page: number
  size: number
  search: string
  status: StatusFilter
  product: ProductLink
  productId: string
  sort: RecipeSort
}

export type RecipeHeaderDraft = {
  name: string
  description: string | null
  productId: string | null
}

export type RecipeContentWrite = {
  yield: RecipeYield | null
  items: Array<{ ingredientId: string; quantity: string; unit: MeasurementUnit }>
  steps: string[]
  notes: string | null
}

const recipePath = (id: string, suffix = '') => `/recipes/${encodeURIComponent(id)}${suffix}`

export function listRecipes(scope: ManagementScope, query: RecipeQuery, signal?: AbortSignal) {
  const params = new URLSearchParams({
    page: String(query.page),
    size: String(query.size),
    status: query.status,
    sort: query.sort,
  })
  if (query.search.trim()) params.set('search', query.search.trim())
  if (query.product) params.set('product', query.product)
  if (query.productId) params.set('productId', query.productId)
  return request<PageOf<RecipeListItem>>(scopedPath(scope, '/recipes', params), {
    method: 'GET',
    signal,
  })
}

export function readRecipeSummary(scope: ManagementScope, signal?: AbortSignal) {
  return request<RecipeSummary>(scopedPath(scope, '/recipes/summary'), { method: 'GET', signal })
}

export function getRecipe(scope: ManagementScope, id: string, signal?: AbortSignal) {
  return request<Recipe>(scopedPath(scope, recipePath(id)), { method: 'GET', signal })
}

export function createRecipe(
  scope: ManagementScope,
  draft: RecipeHeaderDraft,
  idempotencyKey: string,
) {
  return request<Recipe>(scopedPath(scope, '/recipes'), {
    method: 'POST',
    idempotencyKey,
    body: JSON.stringify(draft),
  })
}

export function updateRecipe(
  scope: ManagementScope,
  recipe: Recipe,
  changes: Partial<RecipeHeaderDraft>,
) {
  return request<Recipe>(scopedPath(scope, recipePath(recipe.id)), {
    method: 'PATCH',
    etag: `"${recipe.version}"`,
    body: JSON.stringify(changes),
  })
}

export function saveRecipeDraft(scope: ManagementScope, recipe: Recipe, draft: RecipeContentWrite) {
  return request<Recipe>(scopedPath(scope, recipePath(recipe.id, '/draft')), {
    method: 'PUT',
    etag: `"${recipe.version}"`,
    body: JSON.stringify(draft),
  })
}

export function publishRecipeVersion(
  scope: ManagementScope,
  recipe: Recipe,
  idempotencyKey: string,
) {
  return request<RecipeVersion>(scopedPath(scope, recipePath(recipe.id, '/versions')), {
    method: 'POST',
    etag: `"${recipe.version}"`,
    idempotencyKey,
  })
}

export function changeRecipeStatus(
  scope: ManagementScope,
  recipe: Recipe,
  action: 'archive' | 'restore',
) {
  return request<Recipe>(scopedPath(scope, recipePath(recipe.id, `/${action}`)), {
    method: 'POST',
    etag: `"${recipe.version}"`,
  })
}

export function listRecipeVersions(
  scope: ManagementScope,
  id: string,
  page: number,
  signal?: AbortSignal,
) {
  const params = new URLSearchParams({ page: String(page), size: '20' })
  return request<PageOf<RecipeVersionListItem>>(
    scopedPath(scope, recipePath(id, '/versions'), params),
    { method: 'GET', signal },
  )
}

export function getRecipeVersion(
  scope: ManagementScope,
  id: string,
  number: number,
  signal?: AbortSignal,
) {
  return request<RecipeVersion>(scopedPath(scope, recipePath(id, `/versions/${number}`)), {
    method: 'GET',
    signal,
  })
}

export function recipeFailureMessage(failure: ManagementFailure): string {
  switch (failure.kind) {
    case 'expired':
      return 'Sua sessão expirou. Entre de novo para continuar.'
    case 'denied':
      return 'O acesso às fichas técnicas não está autorizado para o vínculo atual.'
    case 'not-found':
      switch (failure.code) {
        case 'RECIPE_VERSION_NOT_FOUND':
          return 'A versão pedida não existe.'
        case 'PRODUCT_NOT_FOUND':
          return 'O produto escolhido não foi encontrado.'
        case 'INGREDIENT_NOT_FOUND':
          return 'Um dos ingredientes não foi encontrado.'
        default:
          return 'A ficha técnica não foi encontrada.'
      }
    case 'conflict':
      return conflictMessage(failure.code, failure.detail)
    case 'version':
      return 'Outra alteração chegou antes. Recarregue a ficha e tente de novo.'
    case 'invalid':
      switch (failure.code) {
        case 'INCOMPATIBLE_UNIT':
          return 'A unidade precisa ser da mesma dimensão do ingrediente.'
        case 'INVALID_QUANTITY':
          return 'Há uma quantidade inválida. Revise os itens e o rendimento.'
        case 'DUPLICATE_INGREDIENT':
          return 'Cada ingrediente entra uma única vez na ficha.'
        default:
          return failure.detail || 'Revise os dados informados.'
      }
    case 'unavailable':
      return 'A autorização ou o serviço de fichas técnicas não respondeu. Nada foi alterado.'
    case 'aborted':
      return ''
    case 'error':
      return 'Não foi possível concluir a operação.'
  }
}

function conflictMessage(code: string, detail: string) {
  switch (code) {
    case 'RECIPE_NAME_CONFLICT':
      return 'Já existe uma ficha técnica com este nome.'
    case 'PRODUCT_ALREADY_HAS_RECIPE':
      return 'Este produto já tem uma ficha técnica ativa.'
    case 'PRODUCT_ARCHIVED':
      return 'O produto está arquivado e não recebe ficha técnica.'
    case 'INGREDIENT_ARCHIVED':
      return 'Há ingrediente arquivado no rascunho. Troque-o antes de salvar ou publicar.'
    case 'RECIPE_ARCHIVED':
      return 'A ficha está arquivada. Reative-a para alterar.'
    case 'RECIPE_EMPTY':
      return 'Para publicar, a ficha precisa de rendimento e de pelo menos um ingrediente.'
    case 'RECIPE_UNCHANGED':
      return 'O rascunho é igual à versão atual. Não há o que publicar.'
    case 'IDEMPOTENCY_CONFLICT':
      return 'Este envio já foi usado com outros dados. Recarregue e tente de novo.'
    default:
      return detail || 'A operação entrou em conflito com o estado atual.'
  }
}
