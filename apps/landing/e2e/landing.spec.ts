import { test, expect } from '@playwright/test'
import AxeBuilder from '@axe-core/playwright'

test('entrega dez cenas, FAQ e metadados no HTML sem JavaScript', async ({ browser, request }) => {
  const response = await request.get('/')
  expect(response.ok()).toBe(true)
  const html = await response.text()
  expect(html).toContain('application/ld+json')
  const context = await browser.newContext({
    javaScriptEnabled: false,
    baseURL: 'http://localhost:4180',
  })
  try {
    const page = await context.newPage()
    await page.goto('/')
    await expect(page.locator('main > section')).toHaveCount(10)
    await expect(page.locator('h1')).toHaveCount(1)
    await expect(page.locator('html')).toHaveAttribute('lang', 'pt-BR')
    await expect(page.locator('meta[name="description"]')).toHaveAttribute('content', /EMILABS/)
    const schema = JSON.parse(
      (await page.locator('script[type="application/ld+json"]').textContent()) ?? '{}',
    )
    expect(schema['@graph'].map((entity: { '@type': string }) => entity['@type'])).toEqual([
      'Organization',
      'WebSite',
      'WebPage',
      'SoftwareApplication',
    ])
    await page.getByText('O que é Bloom AI?', { exact: true }).click()
    await expect(page.getByText(/Bloom é a camada de inteligência planejada/)).toBeVisible()
    for (const hash of await page
      .locator('a[href^="#"]')
      .evaluateAll((links) => [...new Set(links.map((link) => link.getAttribute('href') ?? ''))])) {
      await expect(page.locator(hash)).toHaveCount(1)
    }
    const social = await page.locator('meta[property="og:image"]').getAttribute('content')
    expect((await request.get(social ?? '')).ok()).toBe(true)
    const robots = await request.get('/robots.txt')
    expect(await robots.text()).toMatch(/User-agent: \*/)
    const canonical = page.locator('link[rel="canonical"]')
    if (await canonical.count()) {
      await expect(canonical).toHaveAttribute('href', /^https:\/\//)
      expect((await request.get('/sitemap.xml')).ok()).toBe(true)
    } else {
      await expect(page.locator('meta[name="robots"]')).toHaveAttribute(
        'content',
        'noindex, nofollow',
      )
      expect(await robots.text()).toContain('Disallow: /')
    }
  } finally {
    await context.close()
  }
})

test('CTAs, abas, galeria e insight funcionam sem erros de execução', async ({ page }) => {
  const errors: string[] = []
  page.on('pageerror', (error) => errors.push(error.message))
  page.on('response', (response) => {
    if (response.status() >= 400) errors.push(response.url())
  })
  await page.goto('/')
  await page.locator('.hero-actions').getByRole('link', { name: 'Conheça a BRASEA' }).click()
  await expect(page).toHaveURL(/#plataforma$/)
  await expect(
    page
      .getByRole('navigation', { name: 'Navegação principal' })
      .getByRole('link', { name: 'Plataforma' }),
  ).toHaveAttribute('aria-current', 'location')
  const overview = page.getByRole('tab', { name: 'Visão geral' })
  await overview.focus()
  await overview.press('ArrowRight')
  await expect(page.getByRole('tab', { name: 'Catálogo' })).toBeFocused()
  await expect(page.getByRole('tabpanel')).toContainText('Produtos e categorias')
  await page.getByRole('tab', { name: 'Ingredientes' }).click()
  await expect(page.getByRole('tabpanel')).toContainText('Uma medida para cada ingrediente')
  await page.getByRole('tab', { name: 'Ingredientes' }).press('End')
  await expect(page.getByRole('tabpanel').getByRole('table')).toBeVisible()
  await page.getByRole('button', { name: 'Próximo segmento' }).click()
  await expect(page.getByRole('heading', { name: 'Pizzarias' })).toBeVisible()
  await page.getByRole('button', { name: 'Segmento anterior' }).press('Enter')
  await expect(page.getByRole('heading', { name: 'Restaurantes' })).toBeVisible()
  await page.getByText('Tomate com saldo reduzido', { exact: true }).click()
  await expect(page.getByText(/Conferir o saldo físico/)).toBeVisible()
  expect(errors).toEqual([])
})

test('menu mobile devolve foco e respeita a preferência por movimento reduzido', async ({
  page,
}) => {
  await page.setViewportSize({ width: 390, height: 844 })
  await page.emulateMedia({ reducedMotion: 'reduce', colorScheme: 'dark' })
  await page.goto('/')
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark')
  const trigger = page.getByRole('button', { name: 'Abrir menu' })
  await trigger.click()
  const nav = page.getByRole('navigation', { name: 'Navegação principal' })
  await expect(nav.getByRole('link', { name: 'Plataforma' })).toBeFocused()
  await page.keyboard.press('Escape')
  await expect(trigger).toBeFocused()
  await trigger.click()
  await nav.getByRole('link', { name: 'Bloom AI' }).click()
  await expect(page.locator('#bloom')).toBeFocused()
  await expect(page).toHaveURL(/#bloom$/)
  await expect(page.locator('h1')).toHaveCSS('animation-name', 'none')
  await expect(page.locator('html')).toHaveCSS('scroll-behavior', 'auto')
})

for (const width of [360, 390, 430, 768, 1024, 1280, 1440, 1920]) {
  test(`sem overflow horizontal em ${width}px`, async ({ page }) => {
    await page.setViewportSize({ width, height: 900 })
    await page.goto('/')
    await expect(page.locator('h1')).toBeVisible()
    await page.evaluate(() => document.fonts.ready)
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(
      width,
    )
  })
}

for (const theme of ['light', 'dark'] as const) {
  test(`tema ${theme}, axe e capturas`, async ({ page }, info) => {
    await page.setViewportSize({ width: 1440, height: 900 })
    await page.emulateMedia({ reducedMotion: 'reduce' })
    await page.goto('/')
    await page.getByLabel('Tema').selectOption(theme)
    await page.reload()
    await expect(page.locator('html')).toHaveAttribute('data-theme', theme)
    await expect(page.getByLabel('Tema')).toHaveValue(theme)
    await page.evaluate(() => document.fonts.ready)
    const results = await new AxeBuilder({ page })
      .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'])
      .analyze()
    expect(results.violations).toEqual([])
    await page.screenshot({ path: info.outputPath(`desktop-${theme}.png`) })
    await page.setViewportSize({ width: 390, height: 844 })
    await page.screenshot({ path: info.outputPath(`mobile-${theme}.png`) })
    if (theme === 'light') {
      await page.evaluate(async () => {
        for (const img of document.images) {
          if (!img.closest('[hidden]')) img.loading = 'eager'
        }
        await Promise.all(
          [...document.images].filter((img) => !img.closest('[hidden]')).map((img) => img.decode()),
        )
      })
      await page.screenshot({ path: info.outputPath('landing-completa.png'), fullPage: true })
    }
  })
}
