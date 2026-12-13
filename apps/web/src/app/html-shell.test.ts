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
    const routeCheck = String.raw`/^\/(?:login|forgot-password)?\/?$/.test(window.location.pathname)`
    expect(script.replace(routeCheck, '')).not.toMatch(/password|senha|token|session/i)
    expect(script.match(/\b(?:localStorage|sessionStorage)\b/g)).toEqual(['localStorage'])
    expect(script.match(/localStorage\.\w+\([^)]*\)/g)).toEqual([
      "localStorage.getItem('brasea.theme')",
    ])
    expect(script).not.toMatch(/\bdocument\.cookie\b/)
    expect(script).not.toMatch(/fetch|XMLHttpRequest|sendBeacon/)
  })

  it('não carrega fontes ou scripts de terceiros', () => {
    expect(html).not.toMatch(/https?:\/\//)
  })
})
