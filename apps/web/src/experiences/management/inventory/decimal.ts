import {
  UNITS,
  type MeasurementDimension,
  type MeasurementUnit,
} from '../ingredients/measurement.ts'

/**
 * Quantidades de estoque só como texto decimal, como no contrato `inventory.v1.yaml`. Nada
 * aqui converte para `number`: validar, normalizar e formatar são operações sobre a string,
 * para que nenhum valor passe por ponto flutuante binário. O servidor recalcula tudo.
 */

const DECIMAL = /^\d{1,12}(\.\d{1,6})?$/
const SIGNED = /^-?\d+(\.\d+)?$/

/** Casas que a conversão para a unidade canônica acrescenta (MG → G divide por 1000). */
const EXTRA_SCALE: Readonly<Record<MeasurementUnit, number>> = {
  MG: 3,
  G: 0,
  KG: -3,
  ML: 0,
  L: -3,
  UNIT: 0,
}

/** Aceita vírgula como separador decimal e remove espaços; não arredonda nada. */
export function normalizeQuantity(raw: string) {
  return raw.trim().replace(/\s+/g, '').replace(',', '.')
}

function decimals(text: string) {
  const fraction = text.split('.')[1] ?? ''
  return fraction.replace(/0+$/, '').length
}

export function isZeroQuantity(text: string) {
  return /^0+(\.0+)?$/.test(text)
}

/**
 * Mensagem para a quantidade informada, ou nulo se for válida. Repete as regras do
 * servidor para orientar antes do envio; o servidor continua sendo a autoridade.
 */
export function quantityIssue(
  raw: string,
  unit: MeasurementUnit,
  dimension: MeasurementDimension,
  allowZero: boolean,
): string | null {
  const text = normalizeQuantity(raw)
  if (!text) return 'Informe a quantidade.'
  if (!DECIMAL.test(text)) {
    return 'Use só números, com até 12 dígitos inteiros e 6 casas decimais.'
  }
  if (!allowZero && isZeroQuantity(text)) return 'A quantidade precisa ser maior que zero.'
  if (UNITS[unit].dimension !== dimension) {
    return 'Escolha uma unidade da mesma dimensão do ingrediente.'
  }
  if (dimension === 'COUNT' && decimals(text) > 0) {
    return 'Ingredientes contados em unidades aceitam só números inteiros.'
  }
  if (decimals(text) + EXTRA_SCALE[unit] > 6) {
    return `Em ${UNITS[unit].symbol}, use no máximo ${6 - EXTRA_SCALE[unit]} casas decimais.`
  }
  return null
}

/** "2500.25" → "2.500,25"; "-0.5" → "−0,5". Agrupa milhares sem converter em número. */
export function formatDecimal(text: string) {
  if (!SIGNED.test(text)) return text
  const negative = text.startsWith('-')
  const [integer = '0', fraction = ''] = (negative ? text.slice(1) : text).split('.')
  const grouped = integer.replace(/\B(?=(\d{3})+(?!\d))/g, '.')
  const body = fraction ? `${grouped},${fraction}` : grouped
  return negative ? `−${body}` : body
}

/** Diferença com sinal explícito: "+2.500" ou "−250". Zero sem sinal. */
export function formatDelta(text: string) {
  if (isZeroQuantity(text.replace(/^-/, ''))) return '0'
  return text.startsWith('-') ? formatDecimal(text) : `+${formatDecimal(text)}`
}

export function isPositiveStock(text: string) {
  return SIGNED.test(text) && !text.startsWith('-') && !isZeroQuantity(text)
}
