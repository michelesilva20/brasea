import {
  request,
  scopedPath,
  type ManagementFailure,
  type ManagementScope,
  type PageOf,
  type RecordStatus,
  type StatusFilter,
} from '../api.ts'
import type { MeasurementDimension, MeasurementUnit } from './measurement.ts'

/**
 * Cliente tipado de ingredientes (contrato `contracts/openapi/ingredients.v1.yaml`).
 * Sem estoque, custo, fornecedor ou receita: só o cadastro e a unidade base.
 */

export type Ingredient = {
  id: string
  organizationId: string
  categoryId: string | null
  categoryName: string | null
  name: string
  description: string | null
  code: string | null
  measurementDimension: MeasurementDimension
  baseUnit: MeasurementUnit
  status: RecordStatus
  createdAt: string
  updatedAt: string
  version: number
}

export type IngredientCategory = {
  id: string
  organizationId: string
  name: string
  description: string | null
  status: RecordStatus
  activeIngredientCount: number
  createdAt: string
  updatedAt: string
  version: number
}

export type IngredientSummary = {
  totalIngredients: number
  activeIngredients: number
  archivedIngredients: number
  activeCategories: number
  activeByDimension: Record<MeasurementDimension, number>
}

export type IngredientSort = 'name,asc' | 'name,desc' | 'code,asc' | 'updatedAt,desc'

export type IngredientQuery = {
  page: number
  size: number
  search: string
  categoryId: string
  dimension: MeasurementDimension | ''
  baseUnit: MeasurementUnit | ''
  status: StatusFilter
  sort: IngredientSort
}

export type IngredientCategoryQuery = {
  page: number
  size: number
  search: string
  status: StatusFilter
}

export type IngredientDraft = {
  name: string
  code: string | null
  categoryId: string | null
  description: string | null
  measurementDimension: MeasurementDimension
  baseUnit: MeasurementUnit
}

/** A dimensão não entra em alterações: o contrato a recusa depois da criação. */
export type IngredientChanges = Partial<Omit<IngredientDraft, 'measurementDimension'>>

export type IngredientCategoryDraft = { name: string; description: string | null }

export function listIngredients(
  scope: ManagementScope,
  query: IngredientQuery,
  signal?: AbortSignal,
) {
  const params = new URLSearchParams({
    page: String(query.page),
    size: String(query.size),
    status: query.status,
    sort: query.sort,
  })
  if (query.search.trim()) params.set('search', query.search.trim())
  if (query.categoryId) params.set('categoryId', query.categoryId)
  if (query.dimension) params.set('dimension', query.dimension)
  if (query.baseUnit) params.set('baseUnit', query.baseUnit)
  return request<PageOf<Ingredient>>(scopedPath(scope, '/ingredients', params), {
    method: 'GET',
    signal,
  })
}

export function readIngredientSummary(scope: ManagementScope, signal?: AbortSignal) {
  return request<IngredientSummary>(scopedPath(scope, '/ingredients/summary'), {
    method: 'GET',
    signal,
  })
}

export function createIngredient(
  scope: ManagementScope,
  draft: IngredientDraft,
  idempotencyKey: string,
) {
  return request<Ingredient>(scopedPath(scope, '/ingredients'), {
    method: 'POST',
    idempotencyKey,
    body: JSON.stringify(draft),
  })
}

export function updateIngredient(
  scope: ManagementScope,
  ingredient: Ingredient,
  changes: IngredientChanges,
) {
  return request<Ingredient>(
    scopedPath(scope, `/ingredients/${encodeURIComponent(ingredient.id)}`),
    { method: 'PATCH', etag: `"${ingredient.version}"`, body: JSON.stringify(changes) },
  )
}

export function changeIngredientStatus(
  scope: ManagementScope,
  ingredient: Ingredient,
  action: 'archive' | 'reactivate',
) {
  return request<Ingredient>(
    scopedPath(scope, `/ingredients/${encodeURIComponent(ingredient.id)}/${action}`),
    { method: 'POST', etag: `"${ingredient.version}"` },
  )
}

export function listIngredientCategories(
  scope: ManagementScope,
  query: IngredientCategoryQuery,
  signal?: AbortSignal,
) {
  const params = new URLSearchParams({
    page: String(query.page),
    size: String(query.size),
    status: query.status,
    sort: 'name,asc',
  })
  if (query.search.trim()) params.set('search', query.search.trim())
  return request<PageOf<IngredientCategory>>(scopedPath(scope, '/ingredient-categories', params), {
    method: 'GET',
    signal,
  })
}

export function createIngredientCategory(
  scope: ManagementScope,
  draft: IngredientCategoryDraft,
  idempotencyKey: string,
) {
  return request<IngredientCategory>(scopedPath(scope, '/ingredient-categories'), {
    method: 'POST',
    idempotencyKey,
    body: JSON.stringify(draft),
  })
}

export function updateIngredientCategory(
  scope: ManagementScope,
  category: IngredientCategory,
  changes: Partial<IngredientCategoryDraft>,
) {
  return request<IngredientCategory>(
    scopedPath(scope, `/ingredient-categories/${encodeURIComponent(category.id)}`),
    { method: 'PATCH', etag: `"${category.version}"`, body: JSON.stringify(changes) },
  )
}

export function changeIngredientCategoryStatus(
  scope: ManagementScope,
  category: IngredientCategory,
  action: 'archive' | 'reactivate',
) {
  return request<IngredientCategory>(
    scopedPath(scope, `/ingredient-categories/${encodeURIComponent(category.id)}/${action}`),
    { method: 'POST', etag: `"${category.version}"` },
  )
}

export function ingredientFailureMessage(failure: ManagementFailure): string {
  switch (failure.kind) {
    case 'expired':
      return 'Sua sessão expirou. Entre de novo para continuar.'
    case 'denied':
      return failure.code === 'BUSINESS_UNIT_NOT_AUTHORIZED'
        ? 'A unidade selecionada não está autorizada para ingredientes.'
        : 'O acesso aos ingredientes não está autorizado para o vínculo atual.'
    case 'not-found':
      return failure.code === 'INGREDIENT_CATEGORY_NOT_FOUND'
        ? 'A categoria de ingrediente não foi encontrada.'
        : 'O ingrediente não foi encontrado.'
    case 'conflict':
      return conflictMessage(failure.code, failure.detail)
    case 'version':
      return 'Outra alteração chegou antes. Recarregue os dados e tente de novo.'
    case 'invalid':
      return failure.code === 'INCOMPATIBLE_UNIT'
        ? 'A unidade base precisa ser da mesma dimensão de medida.'
        : failure.detail || 'Revise os dados informados.'
    case 'unavailable':
      return 'A autorização ou o serviço de ingredientes não respondeu. Nada foi alterado.'
    case 'aborted':
      return ''
    case 'error':
      return 'Não foi possível concluir a operação.'
  }
}

function conflictMessage(code: string, detail: string) {
  switch (code) {
    case 'INGREDIENT_NAME_CONFLICT':
      return 'Já existe um ingrediente com este nome.'
    case 'INGREDIENT_CODE_CONFLICT':
      return 'Já existe um ingrediente com este código.'
    case 'INGREDIENT_CATEGORY_NAME_CONFLICT':
      return 'Já existe uma categoria de ingrediente com este nome.'
    case 'INGREDIENT_CATEGORY_IN_USE':
      return 'A categoria tem ingredientes ativos. Arquive ou mova esses ingredientes antes.'
    case 'INGREDIENT_CATEGORY_ARCHIVED':
      return 'A categoria está arquivada e não recebe ingredientes.'
    case 'MEASUREMENT_DIMENSION_IMMUTABLE':
      return 'A dimensão de medida não muda depois da criação. Escolha uma unidade da mesma dimensão.'
    case 'IDEMPOTENCY_CONFLICT':
      return 'Este envio já foi usado com outros dados. Abra o formulário de novo.'
    default:
      return detail || 'A operação entrou em conflito com o estado atual.'
  }
}
