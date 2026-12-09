import type {
  RecipeEditorErrors,
  RecipeEditorIngredient,
  RecipeEditorOption,
  RecipeEditorValue,
} from '@brasea/ui'
import type { Ingredient } from '../ingredients/ingredients-api.ts'
import { unitSymbol, unitsOf, type MeasurementUnit } from '../ingredients/measurement.ts'
import {
  normalizeQuantity,
  quantityIssue,
  formatDecimal,
  isZeroQuantity,
} from '../inventory/decimal.ts'
import type { RecipeContent, RecipeContentWrite, RecipeItem, YieldUnit } from './recipes-api.ts'

/**
 * Ponte entre o contrato e o Recipe Editor. Quantidades ficam como texto do começo ao fim:
 * vírgula pt-BR vira ponto, e o servidor recalcula a unidade canônica em decimal exato.
 */

export const YIELD_UNITS: ReadonlyArray<RecipeEditorOption & { value: YieldUnit }> = [
  { value: 'PORTION', label: 'porções' },
  { value: 'G', label: 'g' },
  { value: 'KG', label: 'kg' },
  { value: 'ML', label: 'mL' },
  { value: 'L', label: 'L' },
  { value: 'UNIT', label: 'un' },
]

const DECIMAL = /^\d{1,12}(\.\d{1,6})?$/

export function isYieldUnit(value: string): value is YieldUnit {
  return YIELD_UNITS.some((unit) => unit.value === value)
}

export function yieldLabel(unit: YieldUnit) {
  return YIELD_UNITS.find((entry) => entry.value === unit)?.label ?? unit
}

/** "1.5" → "1,5" para exibir, sem converter em número. */
export function displayQuantity(text: string) {
  return formatDecimal(text)
}

let sequence = 0
export function rowKey() {
  sequence += 1
  return `row-${sequence}`
}

/** Opções do seletor: ingredientes ativos e, se já estiverem no rascunho, os arquivados. */
export function editorIngredients(
  active: Ingredient[],
  draftItems: RecipeItem[],
): RecipeEditorIngredient[] {
  const options: RecipeEditorIngredient[] = active.map((ingredient) => ({
    id: ingredient.id,
    label: ingredient.name,
    units: unitsOf(ingredient.measurementDimension).map((unit) => ({
      value: unit,
      label: unitSymbol(unit),
    })),
  }))
  const known = new Set(options.map((option) => option.id))
  for (const item of draftItems) {
    if (known.has(item.ingredientId)) continue
    known.add(item.ingredientId)
    options.push({
      id: item.ingredientId,
      label: item.ingredientName,
      archived: item.ingredientStatus === 'ARCHIVED',
      units: unitsOf(item.measurementDimension).map((unit) => ({
        value: unit,
        label: unitSymbol(unit),
      })),
    })
  }
  return options.sort((a, b) => a.label.localeCompare(b.label, 'pt-BR'))
}

/**
 * Valores do contrato vão para os campos só com a vírgula decimal ("2500.25" → "2500,25"),
 * sem agrupar milhares: assim "2.500" digitado sem vírgula nunca vira ambíguo.
 */
export function toEditorValue(content: RecipeContent): RecipeEditorValue {
  const show = (text: string) => text.replace('.', ',')
  return {
    yieldQuantity: content.yield ? show(content.yield.quantity) : '',
    yieldUnit: content.yield?.unit ?? '',
    items: content.items.map((item) => ({
      key: rowKey(),
      ingredientId: item.ingredientId,
      quantity: show(item.quantity),
      unit: item.unit,
    })),
    steps: content.steps.map((text) => ({ key: rowKey(), text })),
    notes: content.notes ?? '',
  }
}

/** Texto digitado em pt-BR ("1.234,5") → decimal do contrato ("1234.5"). */
export function toContractDecimal(raw: string) {
  const compact = raw.trim().replace(/\s+/g, '')
  const withoutGroups = compact.includes(',') ? compact.replace(/\./g, '') : compact
  return normalizeQuantity(withoutGroups)
}

export type EditorCheck = { errors: RecipeEditorErrors; valid: boolean }

/**
 * Validação antes do envio, espelho das regras do servidor (que continua decidindo):
 * quantidades decimais positivas, inteiros em contagem e porções, sem ingrediente
 * repetido, passos não vazios.
 */
export function checkEditor(
  value: RecipeEditorValue,
  ingredients: RecipeEditorIngredient[],
  dimensions: ReadonlyMap<string, Ingredient['measurementDimension']>,
): EditorCheck {
  const errors: RecipeEditorErrors = { itemErrors: {}, stepErrors: {} }
  let valid = true
  const yieldText = toContractDecimal(value.yieldQuantity)
  if (yieldText || value.yieldUnit) {
    if (!yieldText || !value.yieldUnit) {
      errors.yield = 'Informe a quantidade e a unidade do rendimento.'
    } else if (!DECIMAL.test(yieldText) || isZeroQuantity(yieldText)) {
      errors.yield = 'Use um número maior que zero, com até 6 casas decimais.'
    } else if (
      (value.yieldUnit === 'PORTION' || value.yieldUnit === 'UNIT') &&
      yieldText.includes('.') &&
      !/\.0+$/.test(yieldText)
    ) {
      errors.yield = 'Porções e unidades aceitam só números inteiros.'
    }
    if (errors.yield) valid = false
  }
  const seen = new Set<string>()
  for (const item of value.items) {
    let issue: string | null = null
    const dimension = dimensions.get(item.ingredientId)
    if (!item.ingredientId) issue = 'Escolha o ingrediente.'
    else if (seen.has(item.ingredientId)) issue = 'Este ingrediente já está na ficha.'
    else if (!item.unit) issue = 'Escolha a unidade.'
    else if (dimension) {
      issue = quantityIssue(
        toContractDecimal(item.quantity),
        item.unit as MeasurementUnit,
        dimension,
        false,
      )
    }
    if (item.ingredientId) seen.add(item.ingredientId)
    if (issue) {
      valid = false
      errors.itemErrors![item.key] = issue
    }
  }
  const archived = new Set(ingredients.filter((entry) => entry.archived).map((entry) => entry.id))
  if (value.items.some((item) => archived.has(item.ingredientId))) {
    valid = false
    errors.items = 'Há ingrediente arquivado na ficha. Remova-o ou troque por um ativo.'
  }
  for (const step of value.steps) {
    if (!step.text.trim()) {
      valid = false
      errors.stepErrors![step.key] = 'Descreva o passo ou remova-o.'
    } else if (step.text.length > 1000) {
      valid = false
      errors.stepErrors![step.key] = 'Use no máximo 1000 caracteres.'
    }
  }
  if (value.notes.length > 2000) {
    valid = false
    errors.notes = 'Use no máximo 2000 caracteres.'
  }
  return { errors, valid }
}

export function toContentWrite(value: RecipeEditorValue): RecipeContentWrite {
  const yieldText = toContractDecimal(value.yieldQuantity)
  return {
    yield:
      yieldText && isYieldUnit(value.yieldUnit)
        ? { quantity: yieldText, unit: value.yieldUnit }
        : null,
    items: value.items.map((item) => ({
      ingredientId: item.ingredientId,
      quantity: toContractDecimal(item.quantity),
      unit: item.unit as MeasurementUnit,
    })),
    steps: value.steps.map((step) => step.text.trim()),
    notes: value.notes.trim() ? value.notes.trim() : null,
  }
}

/** Compara o que está na tela com o rascunho salvo, pelo formato do contrato. */
export function sameDraft(value: RecipeEditorValue, saved: RecipeContent) {
  return (
    JSON.stringify(toContentWrite(value)) === JSON.stringify(toContentWrite(toEditorValue(saved)))
  )
}
