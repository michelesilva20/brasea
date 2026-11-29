/**
 * Gera `src/tokens.css` e `src/tokens.generated.ts` a partir dos JSON oficiais dos kits.
 *
 * Fontes oficiais (nunca editadas aqui):
 *  - assets/design-system/primitives.json
 *  - assets/design-system/semantic.light.json
 *  - assets/design-system/semantic.dark.json
 *  - assets/design-system/components.json
 *  - assets/creative/tokens/tokens.json (marca, movimento)
 *
 * Camadas:
 *  1. Primitive: valores fundamentais (marca, espaçamento, raio, tipografia, movimento).
 *  2. Semantic: significado por tema. Carvão #242321 permanece marca e superfície escura;
 *     #191817 é o canvas escuro semântico (semantic.dark.json).
 *  3. Component: propriedades de componentes.
 *
 * Valores marcados como DERIVED não existem nos JSON oficiais; foram derivados nesta missão
 * (BRASEA-ENG-002) e aguardam homologação da proprietária.
 *
 * Uso: `node scripts/generate.ts` (grava) ou `node scripts/generate.ts --check` (falha se defasado).
 */
import { readFileSync, writeFileSync, existsSync } from 'node:fs'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const here = dirname(fileURLToPath(import.meta.url))
const pkgRoot = resolve(here, '..')
const repoRoot = resolve(pkgRoot, '..', '..')

const readJson = <T>(relative: string): T =>
  JSON.parse(readFileSync(resolve(repoRoot, relative), 'utf8')) as T

type SemanticJson = Record<string, string>

interface PrimitivesJson {
  brand: Record<'brasa' | 'terracota' | 'creme' | 'carvao', string>
  spacingPx: number[]
  radiusPx: Record<'xs' | 'sm' | 'md' | 'lg' | 'xl' | 'full', number>
  typography: { family: string; sizePx: Record<string, number> }
  motionMs: Record<string, number>
}

interface ComponentsJson {
  button: { heightPx: number }
  touch: { posHeightPx: number; kitchenHeightPx: number }
}

interface CreativeTokensJson {
  font: { family: string; fallback: string; weights: number[] }
  motion: Record<string, number>
}

/** DERIVED (ENG-002): tokens semânticos ausentes dos JSON oficiais. */
const DERIVED_SEMANTIC = {
  light: {
    // Borda de controle com contraste não textual >= 3:1 contra canvas e surface (WCAG 1.4.11).
    borderControl: '#8C7B68',
  },
  dark: {
    borderControl: '#8A8176',
  },
} as const

const semanticKeys = [
  'canvas',
  'surface',
  'elevated',
  'border',
  'text',
  'muted',
  'primary',
  'onPrimary',
  'success',
  'warning',
  'danger',
  'info',
] as const

const LIGHT_MIX = { towards: 'var(--brasea-color-carvao)', hover: 88, active: 78 }
const DARK_MIX = { towards: 'var(--brasea-color-creme)', hover: 88, active: 78 }

export interface BuiltTokens {
  css: string
  ts: string
}

export function buildTokens(): BuiltTokens {
  const primitives = readJson<PrimitivesJson>('assets/design-system/primitives.json')
  const light = readJson<SemanticJson>('assets/design-system/semantic.light.json')
  const dark = readJson<SemanticJson>('assets/design-system/semantic.dark.json')
  const components = readJson<ComponentsJson>('assets/design-system/components.json')
  const creative = readJson<CreativeTokensJson>('assets/creative/tokens/tokens.json')

  const semanticFor = (theme: SemanticJson, derived: { borderControl: string }) => {
    const values: Record<string, string> = {}
    for (const key of semanticKeys) {
      const value = theme[key]
      if (!value) throw new Error(`Token semântico ausente nos JSON oficiais: ${key}`)
      values[key] = value
    }
    values['borderControl'] = derived.borderControl
    return values
  }
  const semanticLight = semanticFor(light, DERIVED_SEMANTIC.light)
  const semanticDark = semanticFor(dark, DERIVED_SEMANTIC.dark)

  const semanticBlock = (
    values: Record<string, string>,
    indent: string,
    hoverMix: { towards: string; hover: number; active: number },
  ): string => {
    const lines: string[] = []
    const add = (name: string, value: string) => lines.push(`${indent}--brasea-color-${name}: ${value};`)
    add('canvas', values['canvas']!)
    add('surface', values['surface']!)
    add('surface-elevated', values['elevated']!)
    add('border', values['border']!)
    add('border-control', values['borderControl']!) // DERIVED
    add('text-primary', values['text']!)
    add('text-secondary', values['muted']!)
    add('primary', values['primary']!)
    // DERIVED: estados interativos da ação primária (mistura com Carvão no claro, Creme no escuro).
    add(
      'primary-hover',
      `color-mix(in srgb, var(--brasea-color-primary) ${hoverMix.hover}%, ${hoverMix.towards})`,
    )
    add(
      'primary-active',
      `color-mix(in srgb, var(--brasea-color-primary) ${hoverMix.active}%, ${hoverMix.towards})`,
    )
    add('on-primary', values['onPrimary']!)
    add('focus', values['primary']!) // DERIVED: anel de foco usa a ação primária do tema
    add('success', values['success']!)
    add('warning', values['warning']!)
    add('danger', values['danger']!)
    add('info', values['info']!)
    add('disabled-bg', 'var(--brasea-color-border)') // DERIVED
    add('disabled-text', 'var(--brasea-color-text-secondary)') // DERIVED
    return lines.join('\n')
  }

  const editorialLight = [
    '--brasea-editorial-bg: var(--brasea-color-brasa);',
    '--brasea-editorial-fg: var(--brasea-color-creme);',
    '--brasea-editorial-fg-muted: color-mix(in srgb, var(--brasea-color-creme) 88%, transparent);',
    '--brasea-editorial-line: var(--brasea-color-creme);',
    '--brasea-editorial-accent-a: var(--brasea-color-terracota);',
    '--brasea-editorial-accent-b: var(--brasea-color-creme);',
    '--brasea-editorial-accent-c: var(--brasea-color-carvao);',
  ]
  const editorialDark = [
    '--brasea-editorial-bg: var(--brasea-color-carvao);',
    '--brasea-editorial-fg: var(--brasea-color-creme);',
    '--brasea-editorial-fg-muted: color-mix(in srgb, var(--brasea-color-creme) 88%, transparent);',
    '--brasea-editorial-line: var(--brasea-color-creme);',
    '--brasea-editorial-accent-a: var(--brasea-color-terracota);',
    '--brasea-editorial-accent-b: var(--brasea-color-creme);',
    '--brasea-editorial-accent-c: var(--brasea-color-brasa);',
  ]

  const primitiveLines: string[] = []
  const brandLines = (
    [
      ['brasa', primitives.brand.brasa],
      ['terracota', primitives.brand.terracota],
      ['creme', primitives.brand.creme],
      ['carvao', primitives.brand.carvao],
    ] as const
  ).map(([name, value]) => `  --brasea-color-${name}: ${value};`)
  primitiveLines.push(...brandLines)

  const spacingLines = primitives.spacingPx.map((px) => `  --brasea-space-${px}: ${px}px;`)
  const radiusNames: Record<string, string> = {
    xs: 'compact',
    sm: 'controls',
    md: 'cards',
    lg: 'panels',
    xl: 'editorial',
  }
  const radiusLines = Object.entries(primitives.radiusPx).map(([key, px]) =>
    key === 'full'
      ? `  --brasea-radius-full: 9999px;`
      : `  --brasea-radius-${radiusNames[key]}: ${px}px;`,
  )

  const sizes = primitives.typography.sizePx
  const sizeLines = Object.entries(sizes).map(([name, px]) => `  --brasea-font-size-${name}: ${px}px;`)
  const fontFamily = `"Plus Jakarta Sans Variable", "${creative.font.family}", ${creative.font.fallback}`

  const motion = primitives.motionMs
  const motionLines = [
    `  --brasea-duration-feedback: ${motion['feedback']}ms;`,
    `  --brasea-duration-hover: 180ms;`, // ENG-002 (especificação da missão)
    `  --brasea-duration-short: ${motion['short']}ms;`,
    `  --brasea-duration-theme: 250ms;`, // ENG-002 (especificação da missão)
    `  --brasea-duration-panel: ${motion['panel']}ms;`,
    `  --brasea-duration-editorial: ${creative.motion['editorial']}ms;`,
    `  --brasea-duration-narrative: ${creative.motion['narrative']}ms;`,
    `  --brasea-easing-standard: cubic-bezier(0.4, 0, 0.2, 1);`,
    `  --brasea-easing-decelerate: cubic-bezier(0.16, 1, 0.3, 1);`,
  ]

  const opacityLines = [
    `  --brasea-opacity-disabled: 0.55;`,
    `  --brasea-opacity-muted: 0.72;`,
    `  --brasea-opacity-scrim: 0.6;`,
  ]
  const zLines = [
    `  --brasea-z-base: 0;`,
    `  --brasea-z-raised: 10;`,
    `  --brasea-z-overlay: 100;`,
    `  --brasea-z-modal: 200;`,
    `  --brasea-z-toast: 300;`,
  ]

  const componentLines = [
    `  --brasea-button-height-md: ${components.button.heightPx}px;`,
    `  --brasea-button-height-lg: 52px;`, // ENG-002 (autenticação)
    `  --brasea-input-height: 52px;`, // ENG-002 (autenticação)
    `  --brasea-icon-button-size: 44px;`, // alvo de toque >= 44px
    `  --brasea-touch-pos: ${components.touch.posHeightPx}px;`,
    `  --brasea-touch-kitchen: ${components.touch.kitchenHeightPx}px;`,
    `  --brasea-form-max-width: 400px;`,
    `  --brasea-focus-ring-width: 2px;`,
    `  --brasea-focus-ring-offset: 2px;`,
  ]

  const font = [
    `  --brasea-font-family: ${fontFamily};`,
    ...creative.font.weights.map((w) => `  --brasea-font-weight-${w}: ${w};`),
  ]

  const css = [
    '/* GERADO por packages/design-tokens/scripts/generate.ts. Não editar manualmente. */',
    '/* Fontes: assets/design-system/*.json e assets/creative/tokens/tokens.json (inalterados). */',
    '',
    '/* 1. Primitive tokens */',
    ':root {',
    ...primitiveLines,
    ...spacingLines,
    ...radiusLines,
    ...sizeLines,
    ...font,
    ...motionLines,
    ...opacityLines,
    ...zLines,
    '',
    '  /* 3. Component tokens (independentes de tema) */',
    ...componentLines,
    '}',
    '',
    '/* 2. Semantic tokens — tema claro */',
    ':root,',
    '[data-theme="light"] {',
    '  color-scheme: light;',
    semanticBlock(semanticLight, '  ', LIGHT_MIX),
    ...editorialLight.map((l) => `  ${l}`),
    '}',
    '',
    '/* 2. Semantic tokens — tema escuro (canvas #191817; superfície #242321) */',
    '[data-theme="dark"] {',
    '  color-scheme: dark;',
    semanticBlock(semanticDark, '  ', DARK_MIX),
    ...editorialDark.map((l) => `  ${l}`),
    '}',
    '',
    '@media (prefers-color-scheme: dark) {',
    '  :root:not([data-theme]) {',
    '    color-scheme: dark;',
    semanticBlock(semanticDark, '    ', DARK_MIX),
    ...editorialDark.map((l) => `    ${l}`),
    '  }',
    '}',
    '',
  ].join('\n')

  const ts = [
    '// GERADO por packages/design-tokens/scripts/generate.ts. Não editar manualmente.',
    '',
    `export const brand = ${JSON.stringify(primitives.brand, null, 2)} as const`,
    '',
    `export const spacingPx = ${JSON.stringify(primitives.spacingPx)} as const`,
    '',
    `export const radiusPx = ${JSON.stringify(primitives.radiusPx, null, 2)} as const`,
    '',
    `export const semanticLight = ${JSON.stringify(semanticLight, null, 2)} as const`,
    '',
    `export const semanticDark = ${JSON.stringify(semanticDark, null, 2)} as const`,
    '',
  ].join('\n')

  return { css, ts }
}

function main() {
  const { css, ts } = buildTokens()
  const cssPath = resolve(pkgRoot, 'src', 'tokens.css')
  const tsPath = resolve(pkgRoot, 'src', 'tokens.generated.ts')
  if (process.argv.includes('--check')) {
    // Normaliza CRLF (checkout com autocrlf no Windows) antes de comparar.
    const current = (p: string) =>
      existsSync(p) ? readFileSync(p, 'utf8').replace(/\r\n/g, '\n') : ''
    if (current(cssPath) !== css || current(tsPath) !== ts) {
      console.error('Tokens defasados. Execute: pnpm tokens:generate')
      process.exit(1)
    }
    console.log('Tokens atualizados.')
    return
  }
  writeFileSync(cssPath, css, 'utf8')
  writeFileSync(tsPath, ts, 'utf8')
  console.log('Tokens gerados:', cssPath, tsPath)
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main()
}
