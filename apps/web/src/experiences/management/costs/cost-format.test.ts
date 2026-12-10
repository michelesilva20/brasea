import { parsePrice } from '../money.ts'
import { formatCost, formatPercent } from './cost-format.ts'

describe('formatação de custo', () => {
  it.each([
    ['3.500000', 'R$\u00a03,50'],
    ['0.028900', 'R$\u00a00,0289'],
    ['1234567.8', 'R$\u00a01.234.567,80'],
    ['0.00', 'R$\u00a00,00'],
    ['-2.00', '−R$\u00a02,00'],
    ['3.333333', 'R$\u00a03,333333'],
    ['abc', 'abc'],
  ])('%s → %s, sem passar por number', (input, expected) => {
    expect(formatCost(input)).toBe(expected)
  })

  it('formata porcentagem', () => {
    expect(formatPercent('15.28')).toBe('15,28%')
  })

  it('aceita zero só quando pedido', () => {
    expect(parsePrice('0').ok).toBe(false)
    expect(parsePrice('0', { allowZero: true })).toEqual({ ok: true, amount: '0.00' })
    expect(parsePrice('', { missing: 'Informe o valor pago.' })).toEqual({
      ok: false,
      message: 'Informe o valor pago.',
    })
  })
})
