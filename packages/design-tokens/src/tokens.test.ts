import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { buildTokens } from '../scripts/generate.ts'
import { brand, semanticDark, semanticLight } from './index.ts'

const here = (relative: string) => fileURLToPath(new URL(relative, import.meta.url))
/** Lê normalizando CRLF (checkout com autocrlf no Windows). */
const read = (relative: string) => readFileSync(here(relative), 'utf8').replace(/\r\n/g, '\n')
const css = read('./tokens.css')

type Vars = Record<string, string>

/** Extrai as declarações `--nome: valor;` de um bloco que começa no seletor informado. */
function block(selector: string): Vars {
  const start = css.indexOf(`${selector} {`)
  if (start < 0) throw new Error(`Bloco não encontrado: ${selector}`)
  const end = css.indexOf('\n}', start)
  const body = css.slice(start, end)
  const vars: Vars = {}
  for (const match of body.matchAll(/(--[\w-]+):\s*([^;]+);/g)) vars[match[1]!] = match[2]!.trim()
  return vars
}

const primitives = block(':root')
const themes = {
  light: { ...primitives, ...block(':root,\n[data-theme="light"]') },
  dark: { ...primitives, ...block('[data-theme="dark"]') },
} as const

type Rgb = [number, number, number]

function parseHex(hex: string): Rgb {
  const value = hex.replace('#', '')
  return [0, 2, 4].map((i) => parseInt(value.slice(i, i + 2), 16)) as Rgb
}

function resolve(value: string, vars: Vars): Rgb {
  const ref = value.match(/^var\((--[\w-]+)\)$/)
  if (ref) return resolve(vars[ref[1]!]!, vars)
  const mix = value.match(/^color-mix\(in srgb,\s*(.+?)\s+(\d+)%,\s*(.+)\)$/)
  if (mix) {
    const a = resolve(mix[1]!, vars)
    const weight = Number(mix[2]) / 100
    const b = mix[3]!.startsWith('transparent') ? null : resolve(mix[3]!, vars)
    if (!b) return a
    return a.map((channel, i) => channel * weight + b[i]! * (1 - weight)) as Rgb
  }
  if (value.startsWith('#')) return parseHex(value)
  throw new Error(`Valor de cor não suportado no teste: ${value}`)
}

const luminance = ([r, g, b]: Rgb) => {
  const [lr, lg, lb] = [r, g, b].map((channel) => {
    const c = channel / 255
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4
  }) as Rgb
  return 0.2126 * lr + 0.7152 * lg + 0.0722 * lb
}

export function contrast(a: Rgb, b: Rgb) {
  const [hi, lo] = [luminance(a), luminance(b)].sort((x, y) => y - x) as [number, number]
  return (hi + 0.05) / (lo + 0.05)
}

const color = (theme: 'light' | 'dark', token: string) =>
  resolve(themes[theme][`--brasea-${token}`]!, themes[theme])

/** Mistura `fg` (com opacidade `alpha`) sobre `bg`, como o navegador renderiza. */
const over = (fg: Rgb, alpha: number, bg: Rgb) =>
  fg.map((channel, i) => channel * alpha + bg[i]! * (1 - alpha)) as Rgb

describe('tokens: fidelidade aos kits oficiais', () => {
  it('mantém as cores institucionais da marca', () => {
    expect(brand).toMatchObject({
      brasa: '#A92E23',
      terracota: '#E46C42',
      creme: '#F6E9D3',
      carvao: '#242321',
    })
  })

  it('usa #191817 como canvas escuro e preserva o Carvão #242321 como superfície', () => {
    expect(themes.dark['--brasea-color-canvas']).toBe('#191817')
    expect(themes.dark['--brasea-color-surface']).toBe('#242321')
    expect(themes.dark['--brasea-color-carvao']).toBe('#242321')
  })

  it('o semantic.dark oficial continua com o canvas #191817', () => {
    expect(JSON.stringify(semanticDark).toLowerCase()).toContain('#191817')
    expect(JSON.stringify(semanticLight).toLowerCase()).toContain('#faf7f1')
  })

  it('o CSS e o TS gerados estão atualizados em relação aos JSON oficiais', () => {
    const fresh = buildTokens()
    expect(fresh.css).toBe(css)
    expect(fresh.ts).toBe(read('./tokens.generated.ts'))
  })

  it('define as três camadas: primitivos, semânticos e de componente', () => {
    expect(css).toContain('--brasea-color-brasa')
    expect(css).toContain('--brasea-color-primary')
    expect(css).toContain('--brasea-input-height')
    expect(css).toContain('--brasea-button-height-lg')
  })
})

describe('contraste WCAG 2.2 (cálculo local sobre os tokens)', () => {
  it('a função de contraste reproduz os valores de referência', () => {
    expect(contrast([255, 255, 255], [0, 0, 0])).toBeCloseTo(21, 5)
    expect(contrast([119, 119, 119], [255, 255, 255])).toBeCloseTo(4.48, 1)
  })

  const textPairs: [string, string, string][] = [
    ['text-primary', 'canvas', 'texto principal / canvas'],
    ['text-primary', 'surface', 'texto principal / superfície'],
    ['text-primary', 'surface-elevated', 'texto principal / elevada'],
    ['text-secondary', 'canvas', 'texto secundário / canvas'],
    ['text-secondary', 'surface', 'texto secundário / superfície'],
    ['text-secondary', 'surface-elevated', 'texto secundário / elevada'],
    ['primary', 'canvas', 'link primário / canvas'],
    ['primary', 'surface', 'link primário / superfície'],
    ['on-primary', 'primary', 'texto do botão primário'],
    ['on-primary', 'primary-hover', 'botão primário (hover)'],
    ['on-primary', 'primary-active', 'botão primário (active)'],
    ['danger', 'surface', 'erro / superfície'],
    ['danger', 'canvas', 'erro / canvas'],
    ['danger', 'surface-elevated', 'erro / alerta'],
    ['success', 'surface-elevated', 'sucesso / alerta'],
    ['warning', 'surface-elevated', 'aviso / alerta'],
    ['info', 'surface-elevated', 'info / alerta'],
  ]

  for (const theme of ['light', 'dark'] as const) {
    describe(theme, () => {
      it.each(textPairs)('texto %s sobre %s >= 4.5:1 (%s)', (fg, bg) => {
        expect(
          contrast(color(theme, `color-${fg}`), color(theme, `color-${bg}`)),
        ).toBeGreaterThanOrEqual(4.5)
      })

      it.each([
        ['border-control', 'canvas'],
        ['border-control', 'surface'],
        ['focus', 'canvas'],
        ['focus', 'surface'],
      ])('componente de interface %s sobre %s >= 3:1', (fg, bg) => {
        expect(
          contrast(color(theme, `color-${fg}`), color(theme, `color-${bg}`)),
        ).toBeGreaterThanOrEqual(3)
      })

      it('painel editorial: texto >= 4.5:1 sobre o fundo editorial', () => {
        const bg = color(theme, 'editorial-bg')
        expect(contrast(color(theme, 'editorial-fg'), bg)).toBeGreaterThanOrEqual(4.5)
        const muted = over(color(theme, 'editorial-fg'), 0.88, bg)
        expect(contrast(muted, bg)).toBeGreaterThanOrEqual(4.5)
      })
    })
  }
})
