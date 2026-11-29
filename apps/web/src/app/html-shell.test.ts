import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { THEME_STORAGE_KEY } from '@brasea/design-tokens'

const html = readFileSync(resolve(process.cwd(), 'apps/web/index.html'), 'utf8')

describe('index.html', () => {
  it('declara o idioma pt-BR', () => {
    expect(html).toMatch(/<html[^>]*lang="pt-BR"/)
  })

  it('o script anti-flash usa a mesma chave de armazenamento do ThemeProvider', () => {
    expect(html).toContain(`getItem('${THEME_STORAGE_KEY}')`)
  })

  it('o script inline só lê a preferência de tema (não toca em credenciais)', () => {
    const script = (html.match(/<script>([\s\S]*?)<\/script>/)?.[1] ?? '').replace(
      /\/\*[\s\S]*?\*\//g,
      '',
    )
    expect(script).toContain("setAttribute('data-theme'")
    expect(script).not.toMatch(/password|senha|token|session/i)
    expect(script).not.toMatch(/fetch|XMLHttpRequest|sendBeacon/)
  })

  it('não carrega fontes ou scripts de terceiros', () => {
    expect(html).not.toMatch(/https?:\/\//)
  })
})
