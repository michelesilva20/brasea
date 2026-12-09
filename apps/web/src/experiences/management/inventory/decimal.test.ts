import {
  formatDecimal,
  formatDelta,
  isPositiveStock,
  isZeroQuantity,
  normalizeQuantity,
  quantityIssue,
} from './decimal.ts'

describe('quantidades de estoque em texto decimal', () => {
  it('aceita vírgula, recusa sinal, expoente e casas demais', () => {
    expect(normalizeQuantity(' 1,5 ')).toBe('1.5')
    expect(quantityIssue('1,5', 'KG', 'MASS', false)).toBeNull()
    expect(quantityIssue('999999999999.999999', 'G', 'MASS', false)).toBeNull()
    for (const invalid of ['-1', '1e3', '1.1234567', '1234567890123', 'abc', '1.2.3']) {
      expect(quantityIssue(invalid, 'G', 'MASS', false)).not.toBeNull()
    }
    expect(quantityIssue('', 'G', 'MASS', false)).toBe('Informe a quantidade.')
  })

  it('zero só na contagem; contagem de unidades só inteira', () => {
    expect(quantityIssue('0', 'KG', 'MASS', false)).toBe('A quantidade precisa ser maior que zero.')
    expect(quantityIssue('0', 'KG', 'MASS', true)).toBeNull()
    expect(quantityIssue('12', 'UNIT', 'COUNT', false)).toBeNull()
    expect(quantityIssue('12.000', 'UNIT', 'COUNT', false)).toBeNull()
    expect(quantityIssue('1.5', 'UNIT', 'COUNT', false)).toMatch(/inteiros/)
  })

  it('recusa unidade de outra dimensão e conversão canônica com mais de 6 casas', () => {
    expect(quantityIssue('1', 'L', 'MASS', false)).toMatch(/mesma dimensão/)
    expect(quantityIssue('0.001', 'MG', 'MASS', false)).toBeNull()
    expect(quantityIssue('0.0001', 'MG', 'MASS', false)).toBe(
      'Em mg, use no máximo 3 casas decimais.',
    )
    expect(quantityIssue('0.123456', 'KG', 'MASS', false)).toBeNull()
  })

  it('formata em pt-BR sem converter em número', () => {
    expect(formatDecimal('2500.25')).toBe('2.500,25')
    expect(formatDecimal('999999999999999.999999')).toBe('999.999.999.999.999,999999')
    expect(formatDecimal('0')).toBe('0')
    expect(formatDecimal('-250')).toBe('−250')
    expect(formatDelta('2500')).toBe('+2.500')
    expect(formatDelta('-0.5')).toBe('−0,5')
    expect(formatDelta('0')).toBe('0')
    expect(isZeroQuantity('0.000')).toBe(true)
    expect(isPositiveStock('0.000001')).toBe(true)
    expect(isPositiveStock('0')).toBe(false)
  })
})
