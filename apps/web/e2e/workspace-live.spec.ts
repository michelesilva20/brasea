import { mkdirSync } from 'node:fs'
import path from 'node:path'
import AxeBuilder from '@axe-core/playwright'
import { expect, test, type Browser, type Page } from '@playwright/test'
import { settle } from './support/evidence.ts'

const live = process.env['BRASEA_LIVE_ROLES'] === 'true'
const evidence = path.resolve('docs/engineering/evidence/BRASEA-ENG-012')

test.skip(!live, 'Ensaio ao vivo desligado.')

test('workspace autenticado para os quatro papéis', async ({ browser }) => {
  mkdirSync(evidence, { recursive: true })
  const owner = await openRole(browser, 'brasea.dev', required('BRASEA_DEV_USER_PASSWORD'))
  const manager = await openRole(browser, 'brasea.gestor', required('BRASEA_MANAGER_USER_PASSWORD'))
  const cashier = await openRole(browser, 'brasea.caixa', required('BRASEA_CASHIER_USER_PASSWORD'))
  const kitchen = await openRole(
    browser,
    'brasea.kitchen',
    required('BRASEA_KITCHEN_USER_PASSWORD'),
  )

  try {
    await expectWorkspace(owner.page, 'Management')
    await expect(owner.page.getByRole('link', { name: 'Empresa', exact: true })).toBeVisible()
    await expect(owner.page.getByRole('link', { name: 'Equipe', exact: true })).toBeVisible()
    await expect(owner.page.getByRole('link', { name: /Management/ })).toHaveCount(0)
    await expect(owner.page.getByText(/Forno 27/)).toHaveCount(0)
    await settle(owner.page)
    await owner.page.screenshot({
      path: path.join(evidence, 'owner-light-desktop.png'),
      fullPage: true,
    })
    await settle(owner.page)
    await owner.page.getByRole('complementary', { name: 'Navegação da plataforma' }).screenshot({
      path: path.join(evidence, 'owner-switchers.png'),
    })
    await owner.page.getByRole('button', { name: /Menu do perfil/ }).click()
    await settle(owner.page)
    await owner.page.getByRole('dialog', { name: 'Perfil' }).screenshot({
      path: path.join(evidence, 'application-switcher.png'),
    })
    await owner.page.keyboard.press('Escape')
    await owner.page.getByRole('button', { name: /Abrir busca/ }).click()
    const palette = owner.page.getByRole('dialog', { name: 'Buscar na BRASEA' })
    await expect(palette.getByRole('option', { name: /Management/ })).toHaveAttribute(
      'aria-disabled',
      'true',
    )
    await settle(owner.page)
    await palette.screenshot({ path: path.join(evidence, 'command-palette.png') })
    await owner.page.keyboard.press('Escape')

    await owner.page.getByRole('button', { name: 'Ativar tema escuro' }).click()
    await settle(owner.page)
    await owner.page.screenshot({
      path: path.join(evidence, 'owner-dark-desktop.png'),
      fullPage: true,
    })
    const dark = await new AxeBuilder({ page: owner.page }).analyze()
    expect(dark.violations.map((item) => item.id)).toEqual([])
    await owner.page.getByRole('button', { name: 'Ativar tema claro' }).click()
    const light = await new AxeBuilder({ page: owner.page }).analyze()
    expect(light.violations.map((item) => item.id)).toEqual([])

    await manager.page.goto('/app/workspace')
    await expectWorkspace(manager.page, 'Management')
    await expect(manager.page.getByRole('link', { name: 'Empresa', exact: true })).toHaveCount(0)
    await expect(manager.page.getByRole('link', { name: 'Equipe', exact: true })).toBeVisible()
    await expect(manager.page.getByLabel('Unidade')).toBeVisible()
    await settle(manager.page)
    await manager.page.screenshot({
      path: path.join(evidence, 'manager-desktop.png'),
      fullPage: true,
    })

    await cashier.page.goto('/app/workspace')
    await expectWorkspace(cashier.page, 'POS')
    await expect(cashier.page.getByRole('link', { name: 'Empresa', exact: true })).toHaveCount(0)
    await expect(cashier.page.getByRole('link', { name: 'Equipe', exact: true })).toHaveCount(0)
    await expect(cashier.page.getByRole('heading', { name: 'Kitchen' })).toHaveCount(0)
    await settle(cashier.page)
    await cashier.page.screenshot({
      path: path.join(evidence, 'cashier-desktop.png'),
      fullPage: true,
    })

    await kitchen.page.goto('/app/workspace')
    await expectWorkspace(kitchen.page, 'Kitchen')
    await expect(kitchen.page.getByRole('link', { name: 'Empresa', exact: true })).toHaveCount(0)
    await expect(kitchen.page.getByRole('heading', { name: 'POS' })).toHaveCount(0)
    await settle(kitchen.page)
    await kitchen.page.screenshot({
      path: path.join(evidence, 'kitchen-desktop.png'),
      fullPage: true,
    })

    await cashier.page.goto('/app/settings/organization')
    await expect(cashier.page.getByText('Acesso indisponível')).toBeVisible()
    await settle(cashier.page)
    await cashier.page.screenshot({
      path: path.join(evidence, 'acesso-direto-negado.png'),
      fullPage: true,
    })

    await owner.page.route('**/api/v1/identity/organizations', (route) => {
      if (route.request().url().endsWith('/organizations')) {
        return route.fulfill({ status: 200, contentType: 'application/json', body: '[]' })
      }
      return route.fallback()
    })
    await owner.page.evaluate(() => window.localStorage.removeItem('brasea.organization'))
    await owner.page.goto('/app/workspace')
    await expect(owner.page.getByRole('link', { name: 'Abrir onboarding' })).toBeVisible()
    await settle(owner.page)
    await owner.page.screenshot({
      path: path.join(evidence, 'sem-organizacao.png'),
      fullPage: true,
    })
    await owner.page.unroute('**/api/v1/identity/organizations')
    await owner.page.goto('/app/workspace')
    await expect(owner.page.getByRole('heading', { name: 'Management' })).toBeVisible()

    await owner.page.getByRole('link', { name: 'Minha conta' }).first().click()
    await expect(owner.page).toHaveURL(/\/app\/account/)
    await owner.page.goto('/app/workspace')
    await expect(owner.page.getByRole('heading', { name: 'Continuar' })).toBeVisible()
    await settle(owner.page)
    await owner.page.screenshot({ path: path.join(evidence, 'continuidade.png'), fullPage: true })

    for (const viewport of [
      { width: 1920, height: 1080, name: 'desktop-1920' },
      { width: 1366, height: 768, name: 'notebook-1366' },
      { width: 1024, height: 768, name: 'tablet-1024' },
      { width: 768, height: 1024, name: 'tablet-768' },
      { width: 390, height: 844, name: 'mobile-390' },
      { width: 375, height: 667, name: 'mobile-375' },
      { width: 320, height: 700, name: 'mobile-320' },
    ]) {
      await owner.page.setViewportSize({ width: viewport.width, height: viewport.height })
      await expect(owner.page.getByRole('heading', { name: /Olá,/ })).toBeVisible()
      const overflow = await owner.page.evaluate(
        () => document.documentElement.scrollWidth > document.documentElement.clientWidth + 1,
      )
      expect(overflow, viewport.name).toBe(false)
      await settle(owner.page)
      await owner.page.screenshot({
        path: path.join(evidence, `owner-${viewport.name}.png`),
        fullPage: true,
      })
    }

    await kitchen.page.route('**/api/v1/identity/organizations', (route) => route.abort('failed'))
    await kitchen.page.goto('/app/workspace')
    await expect(kitchen.page.getByText('Não foi possível consultar a organização.')).toBeVisible()
    await settle(kitchen.page)
    await kitchen.page.screenshot({
      path: path.join(evidence, 'gateway-indisponivel.png'),
      fullPage: true,
    })
    await kitchen.page.unroute('**/api/v1/identity/organizations')

    await cashier.page.goto('/app/workspace')
    await cashier.page.getByRole('button', { name: /Menu do perfil/ }).click()
    await cashier.page.getByRole('button', { name: 'Sair' }).click()
    await expect(
      cashier.page.getByRole('heading', { name: 'Bem-vindo à sua operação.' }),
    ).toBeVisible()
    await openRole(browser, 'brasea.caixa', required('BRASEA_CASHIER_USER_PASSWORD')).then(
      async (again) => {
        await expectWorkspace(again.page, 'POS')
        await again.context.close()
      },
    )
  } finally {
    await owner.context.close()
    await manager.context.close()
    await cashier.context.close()
    await kitchen.context.close()
  }
})

async function expectWorkspace(page: Page, experience: string) {
  await page.goto('/app/workspace')
  await expect(page.getByRole('heading', { level: 1, name: /Olá,/ })).toBeVisible()
  await expect(page.getByRole('heading', { name: experience })).toBeVisible()
  await expect(page.getByText('Ainda não disponível').first()).toBeVisible()
}

async function openRole(browser: Browser, username: string, password: string) {
  const context = await browser.newContext()
  const page = await context.newPage()
  await page.goto('/login')
  await page.getByRole('link', { name: 'Entrar na BRASEA' }).click()
  await page.locator('#username').fill(username)
  await page.locator('#password').fill(password)
  await page.locator('#kc-login').click()
  await page.waitForURL(/\/app(\/|$)/)
  await expect(page.getByRole('button', { name: /Menu do perfil/ })).toBeVisible()
  return { context, page }
}

function required(name: string) {
  const value = process.env[name]
  if (!value) throw new Error(`Variável ${name} ausente.`)
  return value
}
