/**
 * Espelho de interface do modelo dimensional do operations-service (contrato
 * `ingredients.v1.yaml`). Só rótulos e compatibilidade: conversões e quantidades ficam no
 * servidor, em decimal exato. A interface nunca calcula quantidade com ponto flutuante.
 */

export type MeasurementDimension = 'MASS' | 'VOLUME' | 'COUNT'
export type MeasurementUnit = 'MG' | 'G' | 'KG' | 'ML' | 'L' | 'UNIT'

export const DIMENSIONS: ReadonlyArray<{
  value: MeasurementDimension
  label: string
  description: string
}> = [
  { value: 'MASS', label: 'Massa', description: 'Pesado em miligramas, gramas ou quilos.' },
  { value: 'VOLUME', label: 'Volume', description: 'Medido em mililitros ou litros.' },
  { value: 'COUNT', label: 'Contagem', description: 'Contado em unidades inteiras.' },
]

export const UNITS: Readonly<
  Record<MeasurementUnit, { dimension: MeasurementDimension; symbol: string; name: string }>
> = {
  MG: { dimension: 'MASS', symbol: 'mg', name: 'miligrama' },
  G: { dimension: 'MASS', symbol: 'g', name: 'grama' },
  KG: { dimension: 'MASS', symbol: 'kg', name: 'quilograma' },
  ML: { dimension: 'VOLUME', symbol: 'mL', name: 'mililitro' },
  L: { dimension: 'VOLUME', symbol: 'L', name: 'litro' },
  UNIT: { dimension: 'COUNT', symbol: 'un', name: 'unidade' },
}

/** Unidade canônica de cada dimensão, igual à do domínio (g, mL, un). */
export const CANONICAL_UNIT: Readonly<Record<MeasurementDimension, MeasurementUnit>> = {
  MASS: 'G',
  VOLUME: 'ML',
  COUNT: 'UNIT',
}

const ORDER: MeasurementUnit[] = ['MG', 'G', 'KG', 'ML', 'L', 'UNIT']

export function unitsOf(dimension: MeasurementDimension): MeasurementUnit[] {
  return ORDER.filter((unit) => UNITS[unit].dimension === dimension)
}

export function isCompatible(dimension: MeasurementDimension, unit: MeasurementUnit) {
  return UNITS[unit].dimension === dimension
}

/** Ao trocar a dimensão de um filtro: mantém a unidade se couber, senão limpa. */
export function keepCompatibleUnit(
  dimension: MeasurementDimension | '',
  unit: MeasurementUnit | '',
): MeasurementUnit | '' {
  if (!unit || !dimension) return unit
  return UNITS[unit].dimension === dimension ? unit : ''
}

export function isDimension(value: string): value is MeasurementDimension {
  return value === 'MASS' || value === 'VOLUME' || value === 'COUNT'
}

export function isUnit(value: string): value is MeasurementUnit {
  return Object.hasOwn(UNITS, value)
}

export function dimensionLabel(dimension: MeasurementDimension) {
  return DIMENSIONS.find((item) => item.value === dimension)?.label ?? dimension
}

export function unitLabel(unit: MeasurementUnit) {
  return `${UNITS[unit].name} (${UNITS[unit].symbol})`
}

export function unitSymbol(unit: MeasurementUnit) {
  return UNITS[unit].symbol
}
