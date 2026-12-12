import { readFileSync } from 'node:fs'
import AxeBuilder from '@axe-core/playwright'
import { chromium } from '@playwright/test'

const env = readFileSync('infra/compose/.env', 'utf8')
const password = env.match(/^BRASEA_DEV_USER_PASSWORD=(.*)$/m)?.[1]
if (!password) throw new Error('Credencial local ausente.')
const browser = await chromium.launch()
const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
const page = await context.newPage()
await page.goto('http://localhost:5173/oauth2/authorization/keycloak')
await page.getByRole('heading', { name: 'Bem-vindo à sua operação.' }).waitFor()
await page.getByRole('textbox', { name: 'E-mail profissional' }).fill('brasea.dev')
await page.getByRole('textbox', { name: 'Senha' }).fill(password)
await page.getByRole('button', { name: 'Entrar' }).click()
await page.getByRole('heading', { name: 'Sessão iniciada.' }).waitFor()
await page.evaluate(() => window.localStorage.setItem('brasea.theme', 'dark'))
await page.goto('http://localhost:5173/app/account')
await page.getByRole('heading', { name: 'Minha conta' }).waitFor()
const account = await new AxeBuilder({ page }).withTags(['wcag2aa']).analyze()
await page.setViewportSize({ width: 320, height: 700 })
await page.goto('http://localhost:5173/app/workspace')
await page.getByRole('heading', { name: 'Sessão iniciada.' }).waitFor()
const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)
console.log(JSON.stringify({
  accountDark: account.violations.map((item) => item.id),
  overflow320: overflow,
}))
await browser.close()
