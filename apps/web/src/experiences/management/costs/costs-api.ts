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
import type { RecipeYield } from '../recipes/recipes-api.ts'

/**
 * Cliente tipado de custos (contrato `contracts/openapi/costs.v1.yaml`). Valores e
 * quantidades sempre como texto decimal; todo cálculo é do servidor.
 */

export type CostEntry = {
  ingredientId: string
  number: number
  amount: string
  currency: 'BRL'
  quantity: string
  unit: MeasurementUnit
  recordedAt: string
  recordedByProfileId: string
}

export type IngredientCost = {
  ingredientId: string
  ingredientName: string
  ingredientCode: string | null
  ingredientStatus: RecordStatus
  measurementDimension: MeasurementDimension
  baseUnit: MeasurementUnit
  currentCost: CostEntry | null
  costPerBaseUnit: string | null
}

export type CostSummary = {
  activeIngredients: number
  withCost: number
  withoutCost: number
  publishedRecipes: number
  completeRecipes: number
  incompleteRecipes: number
}

export type CostCoverage = 'COMPLETE' | 'INCOMPLETE' | 'EMPTY'

export type RecipeCostLine = {
  recipeId: string
  recipeName: string
  recipeStatus: RecordStatus
  versionNumber: number | null
  productId: string | null
  productName: string | null
  currency: 'BRL'
  yield: RecipeYield | null
  coverage: CostCoverage
  total: string | null
  missingItems: number
  costPerYieldUnit: string | null
  priceComparison: { price: string; costPercent: string; grossMargin: string } | null
}

export type RecipeCostItem = {
  ingredientId: string
  ingredientName: string
  ingredientStatus: RecordStatus
  quantity: string
  unit: MeasurementUnit
  reference: CostEntry | null
  cost: string | null
}

export type RecipeCost = RecipeCostLine & { items: RecipeCostItem[] }
export type RecipeCostContent = 'PUBLISHED' | 'DRAFT'

export type CostPresence = 'ALL' | 'WITH' | 'WITHOUT'
export type IngredientCostSort = 'name,asc' | 'name,desc' | 'recordedAt,desc' | 'recordedAt,asc'
export type CoverageFilter = 'ALL' | 'COMPLETE' | 'INCOMPLETE'
export type RecipeCostSort = 'name,asc' | 'name,desc'

export type IngredientCostQuery = {
  page: number
  size: number
  search: string
  status: StatusFilter
  cost: CostPresence
  sort: IngredientCostSort
}

export type RecipeCostQuery = {
  page: number
  size: number
  search: string
  coverage: CoverageFilter
  sort: RecipeCostSort
}

export type CostDraft = {
  amount: string
  currency: 'BRL'
  quantity: string
  unit: MeasurementUnit
}

const entriesPath = (ingredientId: string) =>
  `/ingredient-costs/${encodeURIComponent(ingredientId)}/entries`

function listParams(query: { page: number; size: number; search: string; sort: string }) {
  const params = new URLSearchParams({
    page: String(query.page),
    size: String(query.size),
    sort: query.sort,
  })
  if (query.search.trim()) params.set('search', query.search.trim())
  return params
}

export function listIngredientCosts(
  scope: ManagementScope,
  query: IngredientCostQuery,
  signal?: AbortSignal,
) {
  const params = listParams(query)
  params.set('status', query.status)
  params.set('cost', query.cost)
  return request<PageOf<IngredientCost>>(scopedPath(scope, '/ingredient-costs', params), {
    method: 'GET',
    signal,
  })
}

export function readCostSummary(scope: ManagementScope, signal?: AbortSignal) {
  return request<CostSummary>(scopedPath(scope, '/ingredient-costs/summary'), {
    method: 'GET',
    signal,
  })
}

export function listCostEntries(
  scope: ManagementScope,
  ingredientId: string,
  page: number,
  signal?: AbortSignal,
) {
  const params = new URLSearchParams({ page: String(page), size: '10' })
  return request<PageOf<CostEntry>>(scopedPath(scope, entriesPath(ingredientId), params), {
    method: 'GET',
    signal,
  })
}

export function recordIngredientCost(
  scope: ManagementScope,
  ingredientId: string,
  draft: CostDraft,
  idempotencyKey: string,
) {
  return request<CostEntry>(scopedPath(scope, entriesPath(ingredientId)), {
    method: 'POST',
    idempotencyKey,
    body: JSON.stringify(draft),
  })
}

export function listRecipeCosts(
  scope: ManagementScope,
  query: RecipeCostQuery,
  signal?: AbortSignal,
) {
  const params = listParams(query)
  params.set('coverage', query.coverage)
  return request<PageOf<RecipeCostLine>>(scopedPath(scope, '/recipe-costs', params), {
    method: 'GET',
    signal,
  })
}

export function getRecipeCost(
  scope: ManagementScope,
  recipeId: string,
  content: RecipeCostContent,
  signal?: AbortSignal,
) {
  const params = new URLSearchParams({ content })
  return request<RecipeCost>(
    scopedPath(scope, `/recipe-costs/${encodeURIComponent(recipeId)}`, params),
    { method: 'GET', signal },
  )
}

export function costFailureMessage(failure: ManagementFailure): string {
  switch (failure.kind) {
    case 'expired':
      return 'Sua sessão expirou. Entre de novo para continuar.'
    case 'denied':
      return 'O acesso aos custos não está autorizado para o vínculo atual.'
    case 'not-found':
      switch (failure.code) {
        case 'INGREDIENT_NOT_FOUND':
          return 'O ingrediente não foi encontrado.'
        case 'RECIPE_VERSION_NOT_FOUND':
          return 'A ficha técnica ainda não tem versão publicada.'
        default:
          return 'A ficha técnica não foi encontrada.'
      }
    case 'conflict':
      switch (failure.code) {
        case 'INGREDIENT_ARCHIVED':
          return 'O ingrediente está arquivado e não recebe custo novo. Reative-o para registrar.'
        case 'COST_CONFLICT':
          return 'Outro custo foi registrado ao mesmo tempo. Confira o histórico e tente de novo.'
        case 'IDEMPOTENCY_CONFLICT':
          return 'Este envio já foi usado com outros dados. Feche e tente de novo.'
        default:
          return failure.detail || 'A operação entrou em conflito com o estado atual.'
      }
    case 'version':
      return 'Outra alteração chegou antes. Recarregue e tente de novo.'
    case 'invalid':
      switch (failure.code) {
        case 'INVALID_AMOUNT':
          return 'O valor pago é inválido. Use até duas casas decimais.'
        case 'INVALID_QUANTITY':
          return 'A quantidade é inválida.'
        case 'INCOMPATIBLE_UNIT':
          return 'A unidade precisa ser da mesma dimensão do ingrediente.'
        default:
          return failure.detail || 'Revise os dados informados.'
      }
    case 'unavailable':
      return 'A autorização ou o serviço de custos não respondeu. Nada foi alterado.'
    case 'aborted':
      return ''
    case 'error':
      return 'Não foi possível concluir a operação.'
  }
}
