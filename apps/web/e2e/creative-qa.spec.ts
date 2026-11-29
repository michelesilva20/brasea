import { test, type Page } from '@playwright/test'
import { mkdirSync } from 'node:fs'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

/**
 * Capturas reais para Creative QA (ENG-002-R01). Salva em docs/engineering/evidence/BRASEA-ENG-002-R01/.
 * Nenhuma credencial real é usada: apenas texto de exemplo em campos de e-mail inválido.
 */
const here = dirname(fileURLToPath(import.meta.url))
const outDir = resolve(here, '../../../docs/engineering/evidence/BRASEA-ENG-002-R01')
mkdirSync(outDir, { recursive: true })

const INTRO_MS = 1800

async function open(page: Page, path: string) {
  await page.goto(path)
  await page.getByRole('main').waitFor()
  await page.waitForTimeout(INTRO_MS)
}

const shots: Array<{
  name: string
  width: number
  height: number
  scheme: 'light' | 'dark'
  path?: string
}> = [
  { name: 'desktop-light-1440x900', width: 1440, height: 900, scheme: 'light' },
  { name: 'desktop-dark-1440x900', width: 1440, height: 900, scheme: 'dark' },
  { name: 'desktop-wide-light-1920x1080', width: 1920, height: 1080, scheme: 'light' },
  { name: 'notebook-light-1366x768', width: 1366, height: 768, scheme: 'light' },
  { name: 'tablet-landscape-light-1024x768', width: 1024, height: 768, scheme: 'light' },
  { name: 'tablet-portrait-light-768x1024', width: 768, height: 1024, scheme: 'light' },
  { name: 'mobile-light-430x932', width: 430, height: 932, scheme: 'light' },
  { name: 'mobile-light-390x844', width: 390, height: 844, scheme: 'light' },
  { name: 'mobile-dark-390x844', width: 390, height: 844, scheme: 'dark' },
  { name: 'mobile-light-375x667', width: 375, height: 667, scheme: 'light' },
  { name: 'mobile-light-320x640', width: 320, height: 640, scheme: 'light' },
  {
    name: 'forgot-desktop-light-1440x900',
    width: 1440,
    height: 900,
    scheme: 'light',
    path: '/forgot-password',
  },
  {
    name: 'forgot-mobile-dark-390x844',
    width: 390,
    height: 844,
    scheme: 'dark',
    path: '/forgot-password',
  },
]

for (const shot of shots) {
  test(`captura: ${shot.name}`, async ({ browser }) => {
    const context = await browser.newContext({
      viewport: { width: shot.width, height: shot.height },
      colorScheme: shot.scheme,
      locale: 'pt-BR',
    })
    const page = await context.newPage()
    await open(page, shot.path ?? '/login')
    await page.screenshot({
      path: resolve(outDir, `${shot.name}.png`),
      fullPage: shot.width < 1024,
    })
    await context.close()
  })
}

test('captura: estado de validação (desktop light)', async ({ browser }) => {
  const context = await browser.newContext({
    viewport: { width: 1440, height: 900 },
    colorScheme: 'light',
  })
  const page = await context.newPage()
  await open(page, '/login')
  await page.getByLabel('E-mail profissional').fill('nome-sem-dominio')
  await page.getByRole('button', { name: 'Acessar meu espaço' }).click()
  await page.getByText('Informe um e-mail válido').waitFor()
  await page.getByText('Informe sua senha').waitFor()
  await page.waitForTimeout(400)
  await page.screenshot({ path: resolve(outDir, 'validation-desktop-light-1440x900.png') })
  await context.close()
})

test('captura: estado de validação (mobile dark)', async ({ browser }) => {
  const context = await browser.newContext({
    viewport: { width: 390, height: 844 },
    colorScheme: 'dark',
  })
  const page = await context.newPage()
  await open(page, '/login')
  await page.getByRole('button', { name: 'Acessar meu espaço' }).click()
  await page.getByText('Informe seu e-mail').waitFor()
  await page.waitForTimeout(400)
  await page.screenshot({
    path: resolve(outDir, 'validation-mobile-dark-390x844.png'),
    fullPage: true,
  })
  await context.close()
})

test('captura: estado de foco (desktop light)', async ({ browser }) => {
  const context = await browser.newContext({
    viewport: { width: 1440, height: 900 },
    colorScheme: 'light',
  })
  const page = await context.newPage()
  await open(page, '/login')
  await page.getByLabel('E-mail profissional').focus()
  await page.keyboard.press('Tab')
  await page.keyboard.press('Tab')
  await page.waitForTimeout(300)
  await page.screenshot({ path: resolve(outDir, 'focus-desktop-light-1440x900.png') })
  await context.close()
})

test('captura: estado de foco (desktop dark)', async ({ browser }) => {
  const context = await browser.newContext({
    viewport: { width: 1440, height: 900 },
    colorScheme: 'dark',
  })
  const page = await context.newPage()
  await open(page, '/login')
  await page.getByLabel('E-mail profissional').focus()
  await page.waitForTimeout(300)
  await page.screenshot({ path: resolve(outDir, 'focus-input-desktop-dark-1440x900.png') })
  await context.close()
})

test('captura: processamento e indisponibilidade (recuperação, desktop light)', async ({
  browser,
}) => {
  const context = await browser.newContext({
    viewport: { width: 1440, height: 900 },
    colorScheme: 'light',
  })
  const page = await context.newPage()
  await open(page, '/forgot-password')
  await page.getByLabel('E-mail profissional').fill('voce@empresa.com')
  await page.getByRole('button', { name: 'Recuperar acesso' }).click()
  await page.getByText('Recuperação indisponível no momento').waitFor()
  await page.waitForTimeout(400)
  await page.screenshot({ path: resolve(outDir, 'forgot-unavailable-desktop-light-1440x900.png') })
  await context.close()
})
