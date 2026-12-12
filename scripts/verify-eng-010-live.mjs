import { copyFileSync, existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import AxeBuilder from '@axe-core/playwright'
import { chromium } from '@playwright/test'

const out = 'docs/engineering/evidence/BRASEA-ENG-010'
mkdirSync(out, { recursive: true })
const env = readFileSync('infra/compose/.env', 'utf8')
const password = env.match(/^BRASEA_DEV_USER_PASSWORD=(.*)$/m)?.[1]
const isolationPassword = env.match(/^BRASEA_ISOLATION_USER_PASSWORD=(.*)$/m)?.[1]
if (!password || !isolationPassword) throw new Error('Credenciais locais ausentes.')

const shots = 'C:/Users/MICHEL~1.SIL/AppData/Local/Temp/cursor/screenshots'
for (const [source, target] of [
  ['eng010-onboarding-1.png', 'onboarding-etapa-1.png'],
  ['eng010-onboarding-2.png', 'onboarding-etapa-2.png'],
  ['eng010-onboarding-3.png', 'onboarding-etapa-3.png'],
  ['eng010-onboarding-review.png', 'onboarding-revisao.png'],
  ['eng010-workspace.png', 'workspace-organizacao-persistida.png'],
]) {
  const from = `${shots}/${source}`
  if (existsSync(from)) copyFileSync(from, `${out}/${target}`)
}

const browser = await chromium.launch()
const summary = { overflow: {}, axe: [], isolation: {} }

async function login(page, username, secret) {
  await page.goto('http://localhost:5173/oauth2/authorization/keycloak')
  await page.getByRole('heading', { name: 'Bem-vindo à sua operação.' }).waitFor()
  await page.getByRole('textbox', { name: 'E-mail profissional' }).fill(username)
  await page.getByRole('textbox', { name: 'Senha' }).fill(secret)
  await page.getByRole('button', { name: 'Entrar' }).click()
  await page.getByRole('heading', { name: 'Sessão iniciada.' }).waitFor()
}

async function api(page, path, options = {}) {
  return page.evaluate(async ({ path: requestPath, options: request }) => {
    const raw = document.cookie.split('; ').find((part) => part.startsWith('XSRF-TOKEN='))
    const csrf = raw ? decodeURIComponent(raw.slice('XSRF-TOKEN='.length)) : ''
    const headers = { Accept: 'application/json', ...(request.headers ?? {}) }
    if (request.method && request.method !== 'GET') headers['X-XSRF-TOKEN'] = csrf
    if (request.body) headers['Content-Type'] = 'application/json'
    const response = await fetch(requestPath, {
      method: request.method ?? 'GET',
      credentials: request.credentials ?? 'include',
      headers,
      body: request.body,
    })
    const type = response.headers.get('content-type') ?? ''
    let body = null
    if (type.includes('json')) body = await response.json()
    return { status: response.status, type, body }
  }, { path, options })
}

const contextA = await browser.newContext({ viewport: { width: 1440, height: 900 } })
const contextB = await browser.newContext({ viewport: { width: 1440, height: 900 } })
const pageA = await contextA.newPage()
const pageB = await contextB.newPage()
await login(pageA, 'brasea.dev', password)
await login(pageB, 'brasea.isolada', isolationPassword)
const profileB = await api(pageB, '/api/v1/identity/profiles/me', { method: 'PUT' })

const created = await api(pageB, '/api/v1/identity/organizations', {
  method: 'POST',
  headers: { 'Idempotency-Key': 'brasea-isolada0000000000000000001' },
  body: JSON.stringify({
    organization: { displayName: 'Casa Isolada Desenvolvimento', businessType: 'BAR', countryCode: 'BR', defaultCurrency: 'BRL' },
    firstUnit: { displayName: 'Unidade Isolada', city: 'Indaiatuba', timeZone: 'America/Sao_Paulo' },
  }),
})
const orgB = created.body?.organization?.id
const unitB = created.body?.firstUnit?.id
const listA = await api(pageA, '/api/v1/identity/organizations')
const listB = await api(pageB, '/api/v1/identity/organizations')
const orgA = listA.body?.find((item) => item.displayName === 'Casa Aurora Editada')?.id
const unitA = '8db9dae9-6249-416e-a9c1-4945290f4b5a'
const names = (body) => (Array.isArray(body) ? body.map((item) => item.displayName) : null)
const readAofB = await api(pageA, `/api/v1/identity/organizations/${orgB}`)
const readBofA = await api(pageB, `/api/v1/identity/organizations/${orgA}`)
const unitsAofB = await api(pageA, `/api/v1/identity/organizations/${orgB}/units`)
const unitsBofA = await api(pageB, `/api/v1/identity/organizations/${orgA}/units`)
const patchBofA = await api(pageB, `/api/v1/identity/organizations/${orgA}`, {
  method: 'PATCH',
  headers: { 'If-Match': '"1"' },
  body: JSON.stringify({ displayName: 'Casa Invadida' }),
})
const patchAofB = await api(pageA, `/api/v1/identity/organizations/${orgB}`, {
  method: 'PATCH',
  headers: { 'If-Match': '"0"' },
  body: JSON.stringify({ displayName: 'Casa Invadida' }),
})
const unitMismatch = await api(pageA, `/api/v1/identity/organizations/${orgA}/units/${unitB}`)
const replayForeign = await api(pageB, '/api/v1/identity/organizations', {
  method: 'POST',
  headers: { 'Idempotency-Key': 'brasea-182842f4fcf97ae04cae81d51e318db8' },
  body: JSON.stringify({
    organization: { displayName: 'Casa Aurora Desenvolvimento', businessType: 'CAFE', countryCode: 'BR', defaultCurrency: 'BRL' },
    firstUnit: { displayName: 'Unidade Aurora', city: 'Campinas', timeZone: 'America/Sao_Paulo' },
  }),
})
summary.isolation = {
  profileB: profileB.status,
  createdB: created.status,
  listA: names(listA.body),
  listB: names(listB.body),
  readAofB: readAofB.status,
  readBofA: readBofA.status,
  unitsAofB: unitsAofB.status,
  unitsBofA: unitsBofA.status,
  patchBofA: patchBofA.status,
  patchAofB: patchAofB.status,
  unitMismatch: unitMismatch.status,
  replayForeign: replayForeign.status,
  replayOrg: replayForeign.body?.organization?.id ?? replayForeign.body?.code ?? null,
  leakedA: JSON.stringify(replayForeign.body ?? '').includes(orgA),
}

await pageA.screenshot({ path: `${out}/workspace-1440.png` })
await pageA.getByRole('combobox', { name: 'Organização' }).click()
await pageA.screenshot({ path: `${out}/organization-switcher-1440.png` })
await pageA.keyboard.press('Escape')
await pageA.goto('http://localhost:5173/app/settings/organization')
await pageA.getByRole('heading', { name: 'Empresa' }).waitFor()
await pageA.screenshot({ path: `${out}/configuracao-empresa-1440.png`, fullPage: true })
await pageA.goto('http://localhost:5173/app/settings/units')
await pageA.getByRole('heading', { name: 'Unidades' }).waitFor()
await pageA.screenshot({ path: `${out}/unidades-1440.png`, fullPage: true })
await pageA.goto('http://localhost:5173/app/onboarding')
await pageA.getByRole('heading', { name: 'Vamos abrir a empresa.' }).waitFor()
await pageA.screenshot({ path: `${out}/onboarding-1440.png`, fullPage: true })
await pageA.goto('http://localhost:5173/app/account')
await pageA.getByRole('heading', { name: 'Minha conta' }).waitFor()
await pageA.screenshot({ path: `${out}/minha-conta-1440.png`, fullPage: true })

await pageA.evaluate(() => window.localStorage.setItem('brasea.theme', 'dark'))
await pageA.goto('http://localhost:5173/app/onboarding')
await pageA.getByRole('heading', { name: 'Vamos abrir a empresa.' }).waitFor()
await pageA.screenshot({ path: `${out}/onboarding-dark-1440.png`, fullPage: true })
await pageA.goto('http://localhost:5173/app/workspace')
await pageA.getByRole('heading', { name: 'Sessão iniciada.' }).waitFor()
await pageA.screenshot({ path: `${out}/workspace-dark-1440.png` })
await pageA.evaluate(() => window.localStorage.setItem('brasea.theme', 'light'))

const viewports = [
  [1920, 1080],
  [1440, 900],
  [1366, 768],
  [1024, 768],
  [768, 1024],
  [390, 844],
  [375, 667],
  [320, 700],
]
for (const [width, height] of viewports) {
  await pageA.setViewportSize({ width, height })
  await pageA.goto('http://localhost:5173/app/workspace')
  await pageA.getByRole('heading', { name: 'Sessão iniciada.' }).waitFor()
  const overflow = await pageA.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)
  summary.overflow[`${width}x${height}`] = overflow
  if ([1920, 1024, 390, 375, 320].includes(width)) {
    await pageA.screenshot({ path: `${out}/workspace-${width}.png` })
  }
}
await pageA.setViewportSize({ width: 768, height: 1024 })
await pageA.goto('http://localhost:5173/app/onboarding')
await pageA.getByRole('heading', { name: 'Vamos abrir a empresa.' }).waitFor()
await pageA.screenshot({ path: `${out}/onboarding-tablet-768.png`, fullPage: true })
await pageA.setViewportSize({ width: 390, height: 844 })
await pageA.goto('http://localhost:5173/app/onboarding')
await pageA.getByRole('heading', { name: 'Vamos abrir a empresa.' }).waitFor()
await pageA.screenshot({ path: `${out}/onboarding-mobile-390.png`, fullPage: true })

await pageA.setViewportSize({ width: 1440, height: 900 })
await pageA.evaluate(() => window.localStorage.setItem('brasea.theme', 'light'))
const axeTargets = [
  ['/app/account', 'Minha conta'],
  ['/app/onboarding', 'Vamos abrir a empresa.'],
  ['/app/workspace', 'Sessão iniciada.'],
  ['/app/settings/organization', 'Empresa'],
  ['/app/settings/units', 'Unidades'],
]
for (const scheme of ['light', 'dark']) {
  await pageA.evaluate((value) => window.localStorage.setItem('brasea.theme', value), scheme)
  for (const [path, heading] of axeTargets) {
    await pageA.goto(`http://localhost:5173${path}`)
    await pageA.getByRole('heading', { name: heading }).waitFor()
    const results = await new AxeBuilder({ page: pageA })
      .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'])
      .analyze()
    summary.axe.push({
      path,
      scheme,
      violations: results.violations.map((violation) => ({
        id: violation.id,
        impact: violation.impact,
        nodes: violation.nodes.slice(0, 3).map((node) => node.target.join(' ')),
      })),
    })
  }
}

await pageA.goto('http://localhost:5173/preview/workspace')
await pageA.getByRole('heading', { name: 'Olá, Helena.' }).waitFor()
await pageA.screenshot({ path: `${out}/preview-preservado-1440.png` })

await pageB.goto('http://localhost:5173/app/workspace')
await pageB.getByRole('heading', { name: 'Sessão iniciada.' }).waitFor()
await pageB.screenshot({ path: `${out}/workspace-identidade-b-1440.png` })

writeFileSync(`${out}/live-summary.json`, JSON.stringify(summary, null, 2))
console.log(JSON.stringify(summary))
await browser.close()
