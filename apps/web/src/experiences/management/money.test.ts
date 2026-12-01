import { formatMoney, parsePrice, toInput } from './money.ts'

describe('preço do catálogo', () => {
  it('converte o valor digitado em pt-BR sem usar ponto flutuante', () => {
    expect(parsePrice('42,90')).toEqual({ ok: true, amount: '42.90' })
    expect(parsePrice('R$ 1.234,5')).toEqual({ ok: true, amount: '1234.50' })
    expect(parsePrice('42.9')).toEqual({ ok: true, amount: '42.90' })
    expect(parsePrice('7')).toEqual({ ok: true, amount: '7.00' })
    expect(parsePrice('0,01')).toEqual({ ok: true, amount: '0.01' })
    expect(parsePrice('999.999,99')).toEqual({ ok: true, amount: '999999.99' })
    expect(parsePrice('0,1')).toEqual({ ok: true, amount: '0.10' })
  })

  it('recusa valores que o contrato rejeita, sem arredondar', () => {
    expect(parsePrice('').ok).toBe(false)
    expect(parsePrice('10,999')).toEqual({
      ok: false,
      message: 'Use no máximo duas casas decimais.',
    })
    expect(parsePrice('-5').ok).toBe(false)
    expect(parsePrice('0').ok).toBe(false)
    expect(parsePrice('0,00').ok).toBe(false)
    expect(parsePrice('1.000.000,00').ok).toBe(false)
    expect(parsePrice('1e3').ok).toBe(false)
    expect(parsePrice('12,3,4').ok).toBe(false)
    expect(parsePrice('abc').ok).toBe(false)
  })

  it('formata em real e devolve o valor para o campo', () => {
    expect(formatMoney('42.90')).toMatch(/R\$\s?42,90/)
    expect(formatMoney('999999.99')).toMatch(/999\.999,99/)
    expect(toInput('42.90')).toBe('42,90')
  })
})
