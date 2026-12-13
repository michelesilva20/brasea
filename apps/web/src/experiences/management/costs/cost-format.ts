import { formatDecimal } from '../inventory/decimal.ts'

/**
 * Formatação de custo só sobre o texto decimal do contrato. Nada é convertido em `number`
 * nem arredondado aqui: o servidor já entrega o valor final.
 */

const DECIMAL = /^(-?)(\d+)(?:\.(\d+))?$/

/** "3.500000" → "R$ 3,50"; "0.028900" → "R$ 0,0289"; "-2.00" → "−R$ 2,00". */
export function formatCost(amount: string) {
  const match = DECIMAL.exec(amount)
  if (!match) return amount
  const [, sign = '', integer = '0', fraction = ''] = match
  const cents = fraction.replace(/0+$/, '').padEnd(2, '0')
  return `${sign ? '−' : ''}R$\u00a0${formatDecimal(`${integer}.${cents}`)}`
}

/** "15.28" → "15,28%". */
export function formatPercent(value: string) {
  return DECIMAL.test(value) ? `${formatDecimal(value)}%` : value
}
