import { mkdirSync, readFileSync } from 'node:fs'
import { chromium } from '@playwright/test'

const out = 'docs/engineering/evidence/BRASEA-ENG-009'
mkdirSync(out, { recursive: true })
const env = readFileSync('infra/compose/.env', 'utf8')
const password = env.match(/^BRASEA_DEV_USER_PASSWORD=(.*)$/m)?.[1]
if (!password) throw new Error('Senha local ausente.')

const browser = await chromium.launch()
const page = await browser.newPage({ viewport: { width: 1440, height: 900 }, colorScheme: 'light' })

async function login() {
  await page.goto('http://localhost:5173/oauth2/authorization/keycloak')
  await page.getByRole('heading', { name: 'Bem-vindo à sua operação.' }).waitFor()
  await page.getByRole('textbox', { name: 'E-mail profissional' }).fill('brasea.dev')
  await page.getByRole('textbox', { name: 'Senha' }).fill(password)
  await page.getByRole('button', { name: 'Entrar' }).click()
  await page.getByRole('heading', { name: 'Sessão iniciada.' }).waitFor()
}

await login()
await page.screenshot({ path: `${out}/workspace-sem-organizacao-light-1440.png` })
const workspaceOverflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)
console.log(`overflow-workspace=${workspaceOverflow}`)

await page.getByRole('navigation', { name: 'Conta' }).getByRole('link', { name: 'Minha conta' }).click()
await page.getByRole('heading', { name: 'Minha conta' }).waitFor()
await page.getByText('Nenhuma organização disponível para este perfil.').waitFor()
await page.screenshot({ path: `${out}/minha-conta-light-1440.png`, fullPage: true })
const accountOverflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)
console.log(`overflow-account=${accountOverflow}`)

await page.getByRole('button', { name: 'Editar nome' }).click()
await page.getByLabel('Nome de apresentação').waitFor()
await page.screenshot({ path: `${out}/minha-conta-edicao-light-1440.png`, fullPage: true })
await page.getByRole('button', { name: 'Salvar' }).click()
await page.getByRole('status').waitFor()
await page.screenshot({ path: `${out}/minha-conta-feedback-light-1440.png`, fullPage: true })

await page.evaluate(() => window.localStorage.setItem('brasea.theme', 'dark'))
await page.reload()
await page.getByRole('heading', { name: 'Minha conta' }).waitFor()
await page.screenshot({ path: `${out}/minha-conta-dark-1440.png`, fullPage: true })
await page.evaluate(() => window.localStorage.setItem('brasea.theme', 'light'))

await page.setViewportSize({ width: 768, height: 1024 })
await page.goto('http://localhost:5173/app/account')
await page.getByRole('heading', { name: 'Minha conta' }).waitFor()
await page.screenshot({ path: `${out}/minha-conta-tablet-768.png`, fullPage: true })

await page.setViewportSize({ width: 390, height: 844 })
await page.goto('http://localhost:5173/app/account')
await page.getByRole('heading', { name: 'Minha conta' }).waitFor()
const mobileOverflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)
console.log(`overflow-mobile=${mobileOverflow}`)
await page.screenshot({ path: `${out}/minha-conta-mobile-390.png`, fullPage: true })
await page.setViewportSize({ width: 1440, height: 900 })

await page.unrouteAll({ behavior: 'ignoreErrors' })
await page.route('**/api/v1/identity/profiles/me', async (route) => {
  await new Promise((resolve) => setTimeout(resolve, 1200))
  await route.continue()
})
await page.goto('http://localhost:5173/app/account')
await page.locator('main .h-8').first().waitFor()
await page.screenshot({ path: `${out}/minha-conta-loading-1440.png` })
await page.unrouteAll({ behavior: 'ignoreErrors' })

await page.route('**/api/v1/identity/profiles/me', (route) => route.abort('failed'))
await page.goto('http://localhost:5173/app/account')
await page.getByText('Não foi possível consultar o perfil.').waitFor()
await page.screenshot({ path: `${out}/minha-conta-erro-1440.png` })
await page.unrouteAll({ behavior: 'ignoreErrors' })

await page.goto('http://localhost:5173/preview/workspace')
await page.getByRole('heading', { name: 'Olá, Helena.' }).waitFor()
await page.screenshot({ path: `${out}/preview-preservado-1440.png` })

await browser.close()
console.log('capturas da conta gravadas sem senha visível')
