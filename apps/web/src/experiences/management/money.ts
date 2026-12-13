/**
 * Conversão segura do preço digitado em pt-BR para o decimal textual do contrato.
 * Nunca usa float: trabalha com os dígitos. Mais de duas casas é recusado, não arredondado.
 */
export const PRICE_LIMIT = '999999.99'

const formatter = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

export function formatMoney(amount: string, currency = 'BRL') {
  if (currency !== 'BRL' || !/^\d{1,6}(\.\d{1,2})?$/.test(amount)) return `${amount} ${currency}`
  const [integer = '0', fraction = ''] = amount.split('.')
  const cents = BigInt(integer) * 100n + BigInt((fraction + '00').slice(0, 2))
  // Intl aceita number; o valor máximo (99.999.999 centavos) é exato em double.
  return formatter.format(Number(cents) / 100)
}

export type ParsedPrice = { ok: true; amount: string } | { ok: false; message: string }

/** Aceita "42,90", "1.234,5", "42.90" (ponto decimal só sem vírgula e com até 2 casas). */
export function parsePrice(
  input: string,
  {
    subject = 'O preço',
    missing = 'Informe o preço base.',
    allowZero = false,
  }: { subject?: string; missing?: string; allowZero?: boolean } = {},
): ParsedPrice {
  const raw = input.replace(/\s|R\$/g, '')
  if (!raw) return { ok: false, message: missing }
  if (raw.startsWith('-')) return { ok: false, message: `${subject} não pode ser negativo.` }
  let integer: string
  let fraction: string
  if (raw.includes(',')) {
    const [left = '', right = '', ...rest] = raw.split(',')
    if (rest.length > 0) return invalid()
    integer = left.replace(/\./g, '')
    fraction = right
    if (left.includes('.') && !/^\d{1,3}(\.\d{3})+$/.test(left)) return invalid()
  } else if (/^\d+\.\d{1,2}$/.test(raw)) {
    ;[integer = '', fraction = ''] = raw.split('.')
  } else {
    integer = raw.replace(/\.(?=\d{3}(\.|$))/g, '')
    fraction = ''
  }
  if (!/^\d+$/.test(integer) || !/^\d*$/.test(fraction)) return invalid()
  if (fraction.length > 2) return { ok: false, message: 'Use no máximo duas casas decimais.' }
  const normalizedInteger = integer.replace(/^0+(?=\d)/, '')
  if (normalizedInteger.length > 6)
    return { ok: false, message: `${subject} excede o limite permitido.` }
  const amount = `${normalizedInteger}.${(fraction + '00').slice(0, 2)}`
  if (amount === '0.00' && !allowZero) {
    return { ok: false, message: `${subject} precisa ser maior que zero.` }
  }
  return { ok: true, amount }
}

/** Valor do contrato ("42.90") para o campo ("42,90"). */
export function toInput(amount: string) {
  return amount.replace('.', ',')
}

function invalid(): ParsedPrice {
  return { ok: false, message: 'Use um valor como 42,90.' }
}
