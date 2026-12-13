import { request, type ManagementFailure } from '../api.ts'

/**
 * Cliente tipado do cardápio por unidade (contrato `contracts/openapi/menu.v1.yaml`) e do
 * custo dos itens (`costs.v1.yaml`, `/menu-item-costs`). Preços chegam e saem como texto
 * decimal; nenhum cálculo de dinheiro acontece no navegador.
 */

export type MenuScope = { organizationId: string; unitId: string }

export type Money = { amount: string; currency: 'BRL' }
export type PriceSource = 'UNIT' | 'CATALOG'
export type Availability = 'AVAILABLE' | 'PAUSED'
export type AvailabilityFilter = Availability | 'ALL'

export type MenuItem = {
  id: string
  unitId: string
  productId: string
  productName: string
  productSku: string
  categoryId: string
  position: number
  effectivePrice: Money
  priceSource: PriceSource
  catalogPrice: Money
  unitPrice: Money | null
  availability: Availability
  pauseReason: string | null
  hasRecipe: boolean
  version: number
  updatedAt: string
}

export type MenuSection = {
  categoryId: string
  name: string
  position: number
  items: MenuItem[]
}

export type Menu = { unitId: string; version: number; sections: MenuSection[] }

export type MenuSummary = {
  items: number
  paused: number
  withUnitPrice: number
  activeProductsOffMenu: number
  withoutRecipe: number
}

export type MenuCandidate = {
  productId: string
  name: string
  sku: string
  categoryId: string
  categoryName: string
  catalogPrice: Money
  hasRecipe: boolean
}

export type MenuPlacement = {
  unitId: string
  itemId: string
  effectivePrice: Money
  priceSource: PriceSource
  availability: Availability
}

export type MenuItemCostStatus = 'COMPLETE' | 'INCOMPLETE' | 'NO_RECIPE' | 'NOT_PORTIONED'

export type MenuItemCost = {
  menuItemId: string
  productId: string
  productName: string
  recipeId: string | null
  status: MenuItemCostStatus
  missingItems: number
  costPerPortion: string | null
  priceComparison: { price: string; costPercent: string; grossMargin: string } | null
}

export type MenuQuery = { search: string; sectionId: string; availability: AvailabilityFilter }

export type MenuOrder = Array<{ categoryId: string; itemIds: string[] }>

const BASE = '/api/v1/operations/organizations'

export function menuPath(scope: MenuScope, suffix = '', params?: URLSearchParams) {
  const text = params?.toString() ?? ''
  return `${BASE}/${encodeURIComponent(scope.organizationId)}/units/${encodeURIComponent(
    scope.unitId,
  )}/menu${suffix}${text ? `?${text}` : ''}`
}

const itemPath = (scope: MenuScope, itemId: string, action = '') =>
  menuPath(scope, `/items/${encodeURIComponent(itemId)}${action}`)

/** ETag do contrato: a versão entre aspas. */
export const etagOf = (version: number) => `"${version}"`

export function readMenu(scope: MenuScope, query: MenuQuery | null, signal?: AbortSignal) {
  const params = new URLSearchParams()
  if (query) {
    if (query.search.trim()) params.set('search', query.search.trim())
    if (query.sectionId) params.set('sectionId', query.sectionId)
    if (query.availability !== 'ALL') params.set('availability', query.availability)
  }
  return request<Menu>(menuPath(scope, '', params), { method: 'GET', signal })
}

export function readMenuSummary(scope: MenuScope, signal?: AbortSignal) {
  return request<MenuSummary>(menuPath(scope, '/summary'), { method: 'GET', signal })
}

export function listMenuCandidates(scope: MenuScope, search: string, signal?: AbortSignal) {
  const params = new URLSearchParams()
  if (search.trim()) params.set('search', search.trim())
  return request<{ items: MenuCandidate[] }>(menuPath(scope, '/candidates', params), {
    method: 'GET',
    signal,
  })
}

export function addMenuItems(scope: MenuScope, productIds: string[], idempotencyKey: string) {
  return request<{ items: MenuItem[] }>(menuPath(scope, '/items'), {
    method: 'POST',
    idempotencyKey,
    body: JSON.stringify({ productIds }),
  })
}

/** `amount` nulo volta ao preço do catálogo. */
export function changeMenuItemPrice(scope: MenuScope, item: MenuItem, amount: string | null) {
  return request<MenuItem>(itemPath(scope, item.id), {
    method: 'PATCH',
    etag: etagOf(item.version),
    body: JSON.stringify({ unitPrice: amount === null ? null : { amount, currency: 'BRL' } }),
  })
}

export function pauseMenuItem(
  scope: MenuScope,
  itemId: string,
  reason: string | null,
  idempotencyKey: string,
) {
  return request<MenuItem>(itemPath(scope, itemId, '/pause'), {
    method: 'POST',
    idempotencyKey,
    body: JSON.stringify({ reason }),
  })
}

export function resumeMenuItem(scope: MenuScope, itemId: string, idempotencyKey: string) {
  return request<MenuItem>(itemPath(scope, itemId, '/resume'), {
    method: 'POST',
    idempotencyKey,
  })
}

export function removeMenuItem(scope: MenuScope, itemId: string, idempotencyKey: string) {
  return request<void>(itemPath(scope, itemId, '/remove'), { method: 'POST', idempotencyKey })
}

export function reorderMenu(scope: MenuScope, version: number, order: MenuOrder) {
  return request<Menu>(menuPath(scope, '/order'), {
    method: 'PUT',
    etag: etagOf(version),
    body: JSON.stringify({ sections: order }),
  })
}

export function listMenuPlacements(
  organizationId: string,
  productId: string,
  unitId: string | null,
  signal?: AbortSignal,
) {
  const params = new URLSearchParams({ productId })
  if (unitId) params.set('unitId', unitId)
  return request<{ productId: string; items: MenuPlacement[] }>(
    `${BASE}/${encodeURIComponent(organizationId)}/menu-placements?${params.toString()}`,
    { method: 'GET', signal },
  )
}

export function listMenuItemCosts(scope: MenuScope, signal?: AbortSignal) {
  const params = new URLSearchParams({ unitId: scope.unitId })
  return request<{ unitId: string; items: MenuItemCost[] }>(
    `${BASE}/${encodeURIComponent(scope.organizationId)}/menu-item-costs?${params.toString()}`,
    { method: 'GET', signal },
  )
}

/** Ordem atual do cardápio, no formato de PUT …/menu/order. */
export function orderOf(menu: Pick<Menu, 'sections'>): MenuOrder {
  return menu.sections.map((section) => ({
    categoryId: section.categoryId,
    itemIds: section.items.map((item) => item.id),
  }))
}

/** Move um elemento da lista; fora dos limites devolve a própria lista. */
export function move<T>(list: readonly T[], from: number, to: number): T[] {
  if (from === to || from < 0 || to < 0 || from >= list.length || to >= list.length) {
    return [...list]
  }
  const next = [...list]
  const [moved] = next.splice(from, 1)
  next.splice(to, 0, moved as T)
  return next
}

export function menuFailureMessage(failure: ManagementFailure): string {
  switch (failure.kind) {
    case 'expired':
      return 'Sua sessão expirou. Entre de novo para continuar.'
    case 'denied':
      return 'O cardápio desta unidade não está autorizado para o vínculo atual.'
    case 'not-found':
      return failure.code === 'PRODUCT_NOT_FOUND'
        ? 'O produto não foi encontrado no catálogo.'
        : 'O item não está mais no cardápio. Recarregue para ver o estado atual.'
    case 'conflict':
      switch (failure.code) {
        case 'PRODUCT_ARCHIVED':
          return 'O produto foi arquivado no catálogo e não entra no cardápio.'
        case 'CATEGORY_ARCHIVED':
          return 'A categoria do produto está arquivada. Reative-a no catálogo.'
        case 'PRODUCT_ALREADY_ON_MENU':
          return 'Algum produto já está no cardápio desta unidade.'
        case 'IDEMPOTENCY_CONFLICT':
          return 'Este envio já foi usado com outros dados. Feche e tente de novo.'
        default:
          return failure.detail || 'A operação entrou em conflito com o estado atual.'
      }
    case 'version':
      return 'Outra alteração chegou antes. Recarregue o cardápio e tente de novo.'
    case 'invalid':
      switch (failure.code) {
        case 'INVALID_PRICE':
          return 'O preço é inválido. Use um valor entre R$ 0,01 e R$ 999.999,99, com até duas casas.'
        case 'INVALID_MENU_ORDER':
          return 'A ordem enviada não corresponde ao cardápio atual. Recarregue e organize de novo.'
        default:
          return failure.detail || 'Revise os dados informados.'
      }
    case 'unavailable':
      return 'A autorização ou o serviço do cardápio não respondeu. Nada foi alterado.'
    case 'aborted':
      return 'A operação foi cancelada.'
    default:
      return 'Não foi possível concluir agora. Tente de novo.'
  }
}
