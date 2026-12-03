import {
  request,
  scopedPath as path,
  type ManagementFailure,
  type ManagementResult,
  type ManagementScope,
  type PageOf,
  type RecordStatus,
  type StatusFilter,
} from './api.ts'

/** Cliente tipado do catálogo (contrato `contracts/openapi/catalog.v1.yaml`). */

export type { PageOf, StatusFilter }
export type CatalogStatus = RecordStatus
export type Money = { amount: string; currency: 'BRL' }

export type Product = {
  id: string
  organizationId: string
  categoryId: string
  categoryName: string
  name: string
  description: string | null
  sku: string
  basePrice: Money
  status: CatalogStatus
  createdAt: string
  updatedAt: string
  version: number
}

export type Category = {
  id: string
  organizationId: string
  name: string
  description: string | null
  status: CatalogStatus
  activeProductCount: number
  createdAt: string
  updatedAt: string
  version: number
}

export type CatalogSummary = {
  totalProducts: number
  activeProducts: number
  archivedProducts: number
  activeCategories: number
}

export type CatalogScope = ManagementScope

export type ProductSort =
  'name,asc' | 'name,desc' | 'sku,asc' | 'basePrice,asc' | 'basePrice,desc' | 'updatedAt,desc'

export type ProductQuery = {
  page: number
  size: number
  search: string
  categoryId: string
  status: StatusFilter
  sort: ProductSort
}

export type CategoryQuery = { page: number; size: number; search: string; status: StatusFilter }

export type CatalogFailure = ManagementFailure

export type CatalogResult<T> = ManagementResult<T>

export type ProductDraft = {
  name: string
  sku: string
  categoryId: string
  description: string | null
  basePrice: Money
}

export type CategoryDraft = { name: string; description: string | null }

export function listProducts(scope: CatalogScope, query: ProductQuery, signal?: AbortSignal) {
  const params = new URLSearchParams({
    page: String(query.page),
    size: String(query.size),
    status: query.status,
    sort: query.sort,
  })
  if (query.search.trim()) params.set('search', query.search.trim())
  if (query.categoryId) params.set('categoryId', query.categoryId)
  return request<PageOf<Product>>(path(scope, '/products', params), { method: 'GET', signal })
}

export function readSummary(scope: CatalogScope, signal?: AbortSignal) {
  return request<CatalogSummary>(path(scope, '/catalog/summary'), { method: 'GET', signal })
}

export function getProduct(scope: CatalogScope, id: string, signal?: AbortSignal) {
  return request<Product>(path(scope, `/products/${encodeURIComponent(id)}`), {
    method: 'GET',
    signal,
  })
}

export function createProduct(scope: CatalogScope, draft: ProductDraft, idempotencyKey: string) {
  return request<Product>(path(scope, '/products'), {
    method: 'POST',
    idempotencyKey,
    body: JSON.stringify(draft),
  })
}

export function updateProduct(
  scope: CatalogScope,
  product: Product,
  changes: Partial<ProductDraft>,
) {
  return request<Product>(path(scope, `/products/${encodeURIComponent(product.id)}`), {
    method: 'PATCH',
    etag: `"${product.version}"`,
    body: JSON.stringify(changes),
  })
}

export function changeProductStatus(
  scope: CatalogScope,
  product: Product,
  action: 'archive' | 'reactivate',
) {
  return request<Product>(path(scope, `/products/${encodeURIComponent(product.id)}/${action}`), {
    method: 'POST',
    etag: `"${product.version}"`,
  })
}

export function listCategories(scope: CatalogScope, query: CategoryQuery, signal?: AbortSignal) {
  const params = new URLSearchParams({
    page: String(query.page),
    size: String(query.size),
    status: query.status,
    sort: 'name,asc',
  })
  if (query.search.trim()) params.set('search', query.search.trim())
  return request<PageOf<Category>>(path(scope, '/categories', params), { method: 'GET', signal })
}

export function createCategory(scope: CatalogScope, draft: CategoryDraft, idempotencyKey: string) {
  return request<Category>(path(scope, '/categories'), {
    method: 'POST',
    idempotencyKey,
    body: JSON.stringify(draft),
  })
}

export function updateCategory(
  scope: CatalogScope,
  category: Category,
  changes: Partial<CategoryDraft>,
) {
  return request<Category>(path(scope, `/categories/${encodeURIComponent(category.id)}`), {
    method: 'PATCH',
    etag: `"${category.version}"`,
    body: JSON.stringify(changes),
  })
}

export function changeCategoryStatus(
  scope: CatalogScope,
  category: Category,
  action: 'archive' | 'reactivate',
) {
  return request<Category>(
    path(scope, `/categories/${encodeURIComponent(category.id)}/${action}`),
    { method: 'POST', etag: `"${category.version}"` },
  )
}

export function failureMessage(failure: CatalogFailure): string {
  switch (failure.kind) {
    case 'expired':
      return 'Sua sessão expirou. Entre de novo para continuar.'
    case 'denied':
      return failure.code === 'BUSINESS_UNIT_NOT_AUTHORIZED'
        ? 'A unidade selecionada não está autorizada para o catálogo.'
        : 'O acesso ao catálogo não está autorizado para o vínculo atual.'
    case 'not-found':
      return failure.code === 'CATEGORY_NOT_FOUND'
        ? 'A categoria não foi encontrada.'
        : 'O produto não foi encontrado.'
    case 'conflict':
      return conflictMessage(failure.code, failure.detail)
    case 'version':
      return 'Outra alteração chegou antes. Recarregue os dados e tente de novo.'
    case 'invalid':
      return failure.detail || 'Revise os dados informados.'
    case 'unavailable':
      return 'A autorização ou o serviço do catálogo não respondeu. Nada foi alterado.'
    case 'aborted':
      return ''
    case 'error':
      return 'Não foi possível concluir a operação.'
  }
}

function conflictMessage(code: string, detail: string) {
  switch (code) {
    case 'PRODUCT_SKU_CONFLICT':
      return 'Já existe um produto com este SKU.'
    case 'CATEGORY_NAME_CONFLICT':
      return 'Já existe uma categoria com este nome.'
    case 'CATEGORY_IN_USE':
      return 'A categoria tem produtos ativos. Arquive ou mova esses produtos antes.'
    case 'CATEGORY_ARCHIVED':
      return 'A categoria está arquivada e não recebe produtos.'
    case 'IDEMPOTENCY_CONFLICT':
      return 'Este envio já foi usado com outros dados. Abra o formulário de novo.'
    default:
      return detail || 'A operação entrou em conflito com o estado atual.'
  }
}
