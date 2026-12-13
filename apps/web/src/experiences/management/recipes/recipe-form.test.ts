import { checkEditor, toContentWrite, toContractDecimal, toEditorValue } from './recipe-form.ts'

const options = [
  { id: 'a', label: 'Farinha', units: [{ value: 'G', label: 'g' }] },
  { id: 'b', label: 'Ovo', units: [{ value: 'UNIT', label: 'un' }] },
  { id: 'z', label: 'Sal', units: [{ value: 'G', label: 'g' }], archived: true },
]
const dimensions = new Map([
  ['a', 'MASS' as const],
  ['b', 'COUNT' as const],
  ['z', 'MASS' as const],
])
const empty = { yieldQuantity: '', yieldUnit: '', items: [], steps: [], notes: '' }

describe('recipe-form', () => {
  it('converte texto pt-BR em decimal do contrato sem usar número', () => {
    expect(toContractDecimal('1,5')).toBe('1.5')
    expect(toContractDecimal(' 1.234,56 ')).toBe('1234.56')
    expect(toContractDecimal('0.1')).toBe('0.1')
    expect(toContractDecimal('12345678901,123456')).toBe('12345678901.123456')
  })

  it('leva o conteúdo do contrato para o editor só com vírgula decimal, sem agrupar milhares', () => {
    const value = toEditorValue({
      yield: { quantity: '2500', unit: 'G' },
      items: [
        {
          ingredientId: 'a',
          ingredientName: 'Farinha',
          ingredientStatus: 'ACTIVE',
          measurementDimension: 'MASS',
          quantity: '0.125',
          unit: 'KG',
          canonicalQuantity: '125',
          canonicalUnit: 'G',
        },
      ],
      steps: ['Misturar'],
      notes: null,
    })
    expect(value.yieldQuantity).toBe('2500')
    expect(value.items[0]?.quantity).toBe('0,125')
    expect(toContentWrite(value)).toEqual({
      yield: { quantity: '2500', unit: 'G' },
      items: [{ ingredientId: 'a', quantity: '0.125', unit: 'KG' }],
      steps: ['Misturar'],
      notes: null,
    })
  })

  it('recusa duplicado, contagem fracionada, porção fracionada, passo vazio e arquivado', () => {
    const check = checkEditor(
      {
        ...empty,
        yieldQuantity: '2,5',
        yieldUnit: 'PORTION',
        items: [
          { key: '1', ingredientId: 'a', quantity: '10', unit: 'G' },
          { key: '2', ingredientId: 'a', quantity: '5', unit: 'G' },
          { key: '3', ingredientId: 'b', quantity: '1,5', unit: 'UNIT' },
          { key: '4', ingredientId: 'z', quantity: '1', unit: 'G' },
          { key: '5', ingredientId: 'a', quantity: '0', unit: 'G' },
        ],
        steps: [{ key: 's', text: '  ' }],
      },
      options,
      dimensions,
    )
    expect(check.valid).toBe(false)
    expect(check.errors.yield).toMatch(/inteiros/)
    expect(check.errors.itemErrors?.['1']).toBeUndefined()
    expect(check.errors.itemErrors?.['2']).toMatch(/já está/)
    expect(check.errors.itemErrors?.['3']).toMatch(/inteiros/)
    expect(check.errors.items).toMatch(/arquivado/)
    expect(check.errors.stepErrors?.['s']).toMatch(/Descreva/)
  })

  it('aceita rascunho válido e rascunho vazio (sem rendimento)', () => {
    expect(checkEditor(empty, options, dimensions).valid).toBe(true)
    const check = checkEditor(
      {
        ...empty,
        yieldQuantity: '8',
        yieldUnit: 'PORTION',
        items: [{ key: '1', ingredientId: 'a', quantity: '1,25', unit: 'G' }],
        steps: [{ key: 's', text: 'Assar' }],
      },
      options,
      dimensions,
    )
    expect(check.valid).toBe(true)
  })
})
