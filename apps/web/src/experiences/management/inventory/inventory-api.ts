import { request, type ManagementFailure, type PageOf, type RecordStatus } from '../api.ts'
import type { MeasurementDimension, MeasurementUnit } from '../ingredients/measurement.ts'

/**
 * Cliente tipado de estoque (contrato `contracts/openapi/inventory.v1.yaml`). O saldo
 * pertence à unidade de negócio: toda chamada leva `unitId`, inclusive para o OWNER.
 * Quantidades chegam e saem como texto decimal. Sem custo, lote, validade nem transferência.
 */

export type InventoryScope = { organizationId: string; unitId: string }

export type MovementType =
  'RECEIPT' | 'ADJUSTMENT_IN' | 'ADJUSTMENT_OUT' | 'LOSS' | 'COUNT' | 'REVERSAL'
export type RecordableMovementType = Exclude<MovementType, 'REVERSAL'>
export type CanonicalUnit = 'G' | 'ML' | 'UNIT'
export type StockFilter = 'IN_STOCK' | 'OUT_OF_STOCK' | 'ALL'
export type IngredientStatusFilter = RecordStatus | 'ALL'
export type BalanceSort =
  'name,asc' | 'name,desc' | 'onHand,desc' | 'onHand,asc' | 'lastMovementAt,desc'

export type StockBalance = {
  ingredientId: string
  unitId: string
  ingredientName: string
  ingredientCode: string | null
  categoryId: string | null
  categoryName: string | null
  ingredientStatus: RecordStatus
  measurementDimension: MeasurementDimension
  baseUnit: MeasurementUnit
  canonicalUnit: CanonicalUnit
  onHand: string
  reserved: string
  available: string
  onHandInBaseUnit: string
  lastMovementAt: string | null
}

export type StockMovement = {
  id: string
  organizationId: string
  unitId: string
  ingredientId: string
  ingredientName: string
  type: MovementType
  quantity: string
  unit: MeasurementUnit
  delta: string
  balanceAfter: string
  canonicalUnit: CanonicalUnit
  reason: string | null
  reversesMovementId: string | null
  reversedByMovementId: string | null
  actorProfileId: string
  createdAt: string
}

export type InventorySummary = {
  activeIngredients: number
  inStock: number
  outOfStock: number
  movementsLast7Days: number
  lossesLast7Days: number
}

export type BalanceQuery = {
  page: number
  size: number
  search: string
  categoryId: string
  dimension: MeasurementDimension | ''
  ingredientStatus: IngredientStatusFilter
  stock: StockFilter
  sort: BalanceSort
}

export type MovementQuery = {
  page: number
  size: number
  ingredientId: string
  type: MovementType | ''
  from: string
  to: string
}

export type MovementDraft = {
  ingredientId: string
  type: RecordableMovementType
  quantity: string
  unit: MeasurementUnit
  reason: string | null
}

const BASE = '/api/v1/operations/organizations'

export function inventoryPath(scope: InventoryScope, suffix: string, params?: URLSearchParams) {
  const query = params ?? new URLSearchParams()
  query.set('unitId', scope.unitId)
  return `${BASE}/${encodeURIComponent(scope.organizationId)}/inventory${suffix}?${query.toString()}`
}

export function listBalances(scope: InventoryScope, query: BalanceQuery, signal?: AbortSignal) {
  const params = new URLSearchParams({
    page: String(query.page),
    size: String(query.size),
    ingredientStatus: query.ingredientStatus,
    stock: query.stock,
    sort: query.sort,
  })
  if (query.search.trim()) params.set('search', query.search.trim())
  if (query.categoryId) params.set('categoryId', query.categoryId)
  if (query.dimension) params.set('dimension', query.dimension)
  return request<PageOf<StockBalance>>(inventoryPath(scope, '/balances', params), {
    method: 'GET',
    signal,
  })
}

export function readInventorySummary(scope: InventoryScope, signal?: AbortSignal) {
  return request<InventorySummary>(inventoryPath(scope, '/summary'), { method: 'GET', signal })
}

export function listMovements(scope: InventoryScope, query: MovementQuery, signal?: AbortSignal) {
  const params = new URLSearchParams({ page: String(query.page), size: String(query.size) })
  if (query.ingredientId) params.set('ingredientId', query.ingredientId)
  if (query.type) params.set('type', query.type)
  if (query.from) params.set('from', query.from)
  if (query.to) params.set('to', query.to)
  return request<PageOf<StockMovement>>(inventoryPath(scope, '/movements', params), {
    method: 'GET',
    signal,
  })
}

export function recordMovement(
  scope: InventoryScope,
  draft: MovementDraft,
  idempotencyKey: string,
) {
  return request<StockMovement>(inventoryPath(scope, '/movements'), {
    method: 'POST',
    idempotencyKey,
    body: JSON.stringify(draft),
  })
}

export function reverseMovement(
  scope: InventoryScope,
  movementId: string,
  reason: string,
  idempotencyKey: string,
) {
  return request<StockMovement>(
    inventoryPath(scope, `/movements/${encodeURIComponent(movementId)}/reverse`),
    { method: 'POST', idempotencyKey, body: JSON.stringify({ reason }) },
  )
}

export const MOVEMENT_TYPES: Readonly<
  Record<
    MovementType,
    {
      label: string
      description: string
      tone: 'success' | 'danger' | 'info' | 'warning' | 'neutral'
    }
  >
> = {
  RECEIPT: { label: 'Entrada', description: 'Mercadoria recebida.', tone: 'success' },
  ADJUSTMENT_IN: {
    label: 'Ajuste positivo',
    description: 'Correção para mais, com motivo.',
    tone: 'info',
  },
  ADJUSTMENT_OUT: {
    label: 'Ajuste negativo',
    description: 'Correção para menos, com motivo.',
    tone: 'warning',
  },
  LOSS: {
    label: 'Perda',
    description: 'Quebra, vencimento ou descarte, com motivo.',
    tone: 'danger',
  },
  COUNT: {
    label: 'Contagem',
    description: 'Total contado; o sistema registra a diferença.',
    tone: 'neutral',
  },
  REVERSAL: { label: 'Estorno', description: 'Desfaz outra movimentação.', tone: 'neutral' },
}

export function requiresReason(type: MovementType) {
  return (
    type === 'ADJUSTMENT_IN' || type === 'ADJUSTMENT_OUT' || type === 'LOSS' || type === 'REVERSAL'
  )
}

export function isInflow(type: MovementType) {
  return type === 'RECEIPT' || type === 'ADJUSTMENT_IN'
}

/** inventory.manage: entrada e ajustes. inventory.count: contagem e perda (decisão 4 da ENG-016). */
export function recordableTypes(canManage: boolean, canCount: boolean): RecordableMovementType[] {
  const types: RecordableMovementType[] = []
  if (canManage) types.push('RECEIPT', 'ADJUSTMENT_IN', 'ADJUSTMENT_OUT')
  if (canCount) types.push('LOSS', 'COUNT')
  return types
}

export function inventoryFailureMessage(failure: ManagementFailure): string {
  switch (failure.kind) {
    case 'expired':
      return 'Sua sessão expirou. Entre de novo para continuar.'
    case 'denied':
      return failure.code === 'BUSINESS_UNIT_NOT_AUTHORIZED'
        ? 'A unidade selecionada não está autorizada para o estoque.'
        : 'Esta operação de estoque não está autorizada para o vínculo atual.'
    case 'not-found':
      return failure.code === 'STOCK_MOVEMENT_NOT_FOUND'
        ? 'A movimentação não foi encontrada nesta unidade.'
        : 'O ingrediente não foi encontrado.'
    case 'conflict':
      return conflictMessage(failure.code, failure.detail)
    case 'version':
      return 'Outra alteração chegou antes. Recarregue os dados e tente de novo.'
    case 'invalid':
      return invalidMessage(failure.code, failure.detail)
    case 'unavailable':
      return 'A autorização ou o serviço de estoque não respondeu. Nada foi alterado.'
    case 'aborted':
      return ''
    case 'error':
      return 'Não foi possível concluir a operação.'
  }
}

function conflictMessage(code: string, detail: string) {
  switch (code) {
    case 'INSUFFICIENT_STOCK':
      return 'O saldo da unidade não cobre esta saída. Nada foi alterado.'
    case 'INGREDIENT_ARCHIVED':
      return 'O ingrediente está arquivado e não recebe entradas. Saídas, perdas e contagens continuam permitidas.'
    case 'MOVEMENT_ALREADY_REVERSED':
      return 'Esta movimentação já foi estornada.'
    case 'MOVEMENT_NOT_REVERSIBLE':
      return detail || 'Esta movimentação não pode ser estornada.'
    case 'IDEMPOTENCY_CONFLICT':
      return 'Este envio já foi usado com outros dados. Abra o formulário de novo.'
    default:
      return detail || 'A operação entrou em conflito com o estado atual.'
  }
}

function invalidMessage(code: string, detail: string) {
  switch (code) {
    case 'UNIT_CONTEXT_REQUIRED':
      return 'Selecione uma unidade de negócio para consultar o estoque.'
    case 'INCOMPATIBLE_UNIT':
      return 'Escolha uma unidade da mesma dimensão do ingrediente.'
    default:
      return detail || 'Revise os dados informados.'
  }
}
