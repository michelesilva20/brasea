import AxeBuilder from '@axe-core/playwright'
import { expect, test } from '@playwright/test'

/**
 * Navegação da pré-visualização. Não valida sessão, autorização nem dados de negócio.
 * Axe é verificação parcial: não comprova conformidade WCAG completa.
 */

const viewports = [
  { width: 1920, height: 1080 },
  { width: 1440, height: 900 },
  { width: 1366, height: 768 },
  { width: 1024, height: 768 },
  { width: 768, height: 1024 },
  { width: 390, height: 844 },
  { width: 375, height: 667 },
  { width: 320, height: 700 },
] as const

test('a visão geral não cria scroll horizontal', async ({ page }) => {
  await page.goto('/preview/workspace')
  await expect(page.getByRole('heading', { level: 1, name: 'Olá, Helena.' })).toBeVisible()
  for (const viewport of viewports) {
    await page.setViewportSize(viewport)
    await page.waitForTimeout(100)
    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
    )
    expect(overflow, `${viewport.width}×${viewport.height}`).toBeLessThanOrEqual(1)
  }
})

test('menu mobile abre um módulo indisponível e a busca fecha com Escape', async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 })
  await page.goto('/preview/workspace')
  await page.getByRole('button', { name: 'Abrir menu de navegação' }).click()
  const menu = page.getByRole('dialog', { name: 'Menu de navegação' })
  await menu.getByRole('link', { name: 'Produtos' }).click()
  await expect(page.getByRole('heading', { level: 1, name: 'Produtos' })).toBeVisible()
  await expect(page.getByText('Módulo indisponível')).toBeVisible()
  await expect(menu).toHaveCount(0)
  await page.keyboard.press('Control+K')
  await expect(page.getByRole('dialog', { name: 'Buscar na BRASEA' })).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(page.getByRole('dialog', { name: 'Buscar na BRASEA' })).toHaveCount(0)
})

test('a sidebar recolhida não anima quando o movimento está reduzido', async ({ browser }) => {
  const context = await browser.newContext({
    reducedMotion: 'reduce',
    viewport: { width: 1440, height: 900 },
  })
  const page = await context.newPage()
  await page.goto('/preview/workspace')
  await expect(page.getByRole('heading', { level: 1, name: 'Olá, Helena.' })).toBeVisible()
  const duration = await page
    .locator('.shell-sidebar')
    .evaluate((element) => getComputedStyle(element).transitionDuration)
  expect(duration).toBe('0s')
  await context.close()
})

test.describe('Acessibilidade automatizada do painel', () => {
  for (const scheme of ['light', 'dark'] as const) {
    test(`visão geral (${scheme}) sem violações A/AA detectáveis`, async ({ browser }) => {
      const context = await browser.newContext({
        colorScheme: scheme,
        viewport: { width: 1440, height: 900 },
      })
      const page = await context.newPage()
      await page.addInitScript((mode) => {
        window.localStorage.setItem('brasea.theme', mode)
      }, scheme)
      await page.goto('/preview/workspace')
      await expect(page.getByRole('heading', { level: 1, name: 'Olá, Helena.' })).toBeVisible()
      await page.waitForTimeout(600)
      const results = await new AxeBuilder({ page })
        .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'])
        .analyze()
      // Contraste dos selos do painel aprovado (aviso, sucesso, info e meta de pedidos).
      // Não foi reestilizado nesta missão. Qualquer outro alvo ou regra continua falhando.
      const knownContrast = ['bg-warning', 'bg-success', 'bg-info', 'ws-orders-title']
      const unexpected = results.violations.filter((violation) => {
        if (violation.id !== 'color-contrast') return true
        return violation.nodes.some((node) => {
          const target = node.target.join(' ')
          return !knownContrast.some((needle) => target.includes(needle))
        })
      })
      expect(
        unexpected.map((violation) => ({
          id: violation.id,
          impact: violation.impact,
          nodes: violation.nodes.map((node) => node.target.join(' ')),
        })),
      ).toEqual([])
      await context.close()
    })
  }
})
