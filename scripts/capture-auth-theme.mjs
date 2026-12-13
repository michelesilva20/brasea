import { mkdirSync, readFileSync } from 'node:fs'
import { chromium } from '@playwright/test'

const out = 'docs/engineering/evidence/BRASEA-ENG-008'
mkdirSync(out, { recursive: true })
const env = readFileSync('infra/compose/.env', 'utf8')
const password = env.match(/^BRASEA_DEV_USER_PASSWORD=(.*)$/m)?.[1]
if (!password) throw new Error('Senha local ausente.')

const browser = await chromium.launch()
const page = await browser.newPage({ viewport: { width: 1440, height: 900 }, colorScheme: 'light' })
await page.goto('http://localhost:5173/oauth2/authorization/keycloak')
await page.getByRole('heading', { name: 'Bem-vindo à sua operação.' }).waitFor()
const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)
console.log(`overflow-light=${overflow}`)
await page.screenshot({ path: `${out}/keycloak-login-light-1440.png` })

await page.getByRole('textbox', { name: 'E-mail profissional' }).fill('brasea.dev')
await page.getByRole('textbox', { name: 'Senha' }).fill('senha-incorreta')
await page.getByRole('button', { name: 'Entrar' }).click()
await page.getByText(/Nao foi possivel entrar|Não foi possível entrar/).waitFor()
await page.screenshot({ path: `${out}/keycloak-invalid-light-1440.png` })

await page.getByRole('link', { name: 'Esqueci minha senha' }).click()
await page.getByRole('heading', { name: /Recuperar acesso/ }).waitFor()
await page.screenshot({ path: `${out}/keycloak-recovery-light-1440.png` })

const dark = await browser.newPage({ viewport: { width: 1440, height: 900 }, colorScheme: 'dark' })
await dark.goto('http://localhost:5173/oauth2/authorization/keycloak')
await dark.getByRole('heading', { name: 'Bem-vindo à sua operação.' }).waitFor()
await dark.screenshot({ path: `${out}/keycloak-login-dark-1440.png` })
await dark.close()

const mobile = await browser.newPage({ viewport: { width: 390, height: 844 }, colorScheme: 'light' })
await mobile.goto('http://localhost:5173/oauth2/authorization/keycloak')
await mobile.getByRole('heading', { name: 'Bem-vindo à sua operação.' }).waitFor()
const mobileOverflow = await mobile.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)
console.log(`overflow-mobile=${mobileOverflow}`)
await mobile.screenshot({ path: `${out}/keycloak-login-mobile-390.png`, fullPage: true })
await mobile.close()

await page.goto('http://localhost:5173/oauth2/authorization/keycloak')
await page.getByRole('textbox', { name: 'E-mail profissional' }).fill('brasea.dev')
await page.getByRole('textbox', { name: 'Senha' }).fill(password)
await page.getByRole('button', { name: 'Entrar' }).click()
await page.getByRole('heading', { name: 'Sessão iniciada.' }).waitFor()
await page.screenshot({ path: `${out}/authenticated-workspace-1440.png` })
await page.getByRole('button', { name: 'Sair' }).click()
await page.waitForURL(/login|openid-connect\/logout|8180/)
await page.screenshot({ path: `${out}/after-logout-1440.png` })
await browser.close()
console.log('capturas gravadas sem senha visível')
