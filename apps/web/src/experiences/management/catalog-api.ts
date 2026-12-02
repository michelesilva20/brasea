import { readCsrfToken } from '../authentication/session.ts'

/** Cliente tipado do catálogo (contrato `contracts/openapi/catalog.v1.yaml`). */

export type CatalogStatus = 'ACTIVE' | 'ARCHIVED'
export type StatusFilter = CatalogStatus | 'ALL'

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

export type PageOf<T> = {
  items: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export type CatalogSummary = {
  totalProducts: number
  activeProducts: number
  archivedProducts: number
  activeCategories: number
}

/** Contexto autorizado no servidor. unitId só segue para papéis com escopo de unidade. */
export type CatalogScope = { organizationId: string; unitId: string | null }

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

export type CatalogFailure =
  | { kind: 'expired' }
  | { kind: 'denied'; code: string }
  | { kind: 'not-found'; code: string }
  | { kind: 'conflict'; code: string; detail: string }
  | { kind: 'version'; code: string }
  | { kind: 'invalid'; code: string; detail: string }
  | { kind: 'unavailable'; code: string }
  | { kind: 'aborted' }
  | { kind: 'error' }

export type CatalogResult<T> =
  { ok: true; body: T; replayed?: boolean } | { ok: false; failure: CatalogFailure }

export type ProductDraft = {
  name: string
  sku: string
  categoryId: string
  description: string | null
  basePrice: Money
}

export type CategoryDraft = { name: string; description: string | null }

const BASE = '/api/v1/operations/organizations'

function path(scope: CatalogScope, suffix: string, params?: URLSearchParams) {
  const query = params ?? new URLSearchParams()
  if (scope.unitId) query.set('unitId', scope.unitId)
  const text = query.toString()
  return `${BASE}/${encodeURIComponent(scope.organizationId)}${suffix}${text ? `?${text}` : ''}`
}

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

async function request<T>(
  url: string,
  options: {
    method: 'GET' | 'POST' | 'PATCH'
    body?: string
    etag?: string
    idempotencyKey?: string
    signal?: AbortSignal | undefined
  },
): Promise<CatalogResult<T>> {
  let response: Response
  try {
    const headers: Record<string, string> = { Accept: 'application/json' }
    if (options.method !== 'GET') headers['X-XSRF-TOKEN'] = readCsrfToken()
    if (options.body) headers['Content-Type'] = 'application/json'
    if (options.etag) headers['If-Match'] = options.etag
    if (options.idempotencyKey) headers['Idempotency-Key'] = options.idempotencyKey
    response = await fetch(url, {
      method: options.method,
      credentials: 'include',
      headers,
      body: options.body,
      signal: options.signal,
    })
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') {
      return { ok: false, failure: { kind: 'aborted' } }
    }
    return { ok: false, failure: { kind: 'unavailable', code: 'NETWORK' } }
  }
  if (response.ok) {
    try {
      return {
        ok: true,
        body: (await response.json()) as T,
        replayed: response.headers.get('Idempotent-Replayed') === 'true',
      }
    } catch {
      return { ok: false, failure: { kind: 'error' } }
    }
  }
  const problem = await readProblem(response)
  switch (response.status) {
    case 401:
      return { ok: false, failure: { kind: 'expired' } }
    case 403:
      return { ok: false, failure: { kind: 'denied', code: problem.code } }
    case 404:
      return { ok: false, failure: { kind: 'not-found', code: problem.code } }
    case 409:
      return {
        ok: false,
        failure: { kind: 'conflict', code: problem.code, detail: problem.detail },
      }
    case 412:
    case 428:
      return { ok: false, failure: { kind: 'version', code: problem.code } }
    case 400:
      return { ok: false, failure: { kind: 'invalid', code: problem.code, detail: problem.detail } }
    case 502:
    case 503:
    case 504:
      return { ok: false, failure: { kind: 'unavailable', code: problem.code } }
    default:
      return { ok: false, failure: { kind: 'error' } }
  }
}

async function readProblem(response: Response) {
  try {
    const body = (await response.json()) as { code?: unknown; detail?: unknown }
    return {
      code: typeof body.code === 'string' ? body.code : '',
      detail: typeof body.detail === 'string' ? body.detail : '',
    }
  } catch {
    return { code: '', detail: '' }
  }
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
