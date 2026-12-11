import { mkdirSync } from 'node:fs'
import path from 'node:path'
import AxeBuilder from '@axe-core/playwright'
import { expect, test, type Browser, type Page } from '@playwright/test'
import { capture } from './support/evidence.ts'

const live = process.env['BRASEA_LIVE_ROLES'] === 'true'
const ORG = '0c17a22a-6d26-49cb-9d5b-847f26184ee8'
const CENTRO = '8db9dae9-6249-416e-a9c1-4945290f4b5a'
const NORTE = '213fdb78-a37b-44e0-b343-fed7594ba070'
const OTHER_ORG = '4c87c555-cb29-4c23-a692-efb695bebca5'
const evidence = path.resolve('docs/engineering/evidence/BRASEA-ENG-011')

test.skip(!live, 'Ensaio ao vivo desligado.')

test('quatro papéis reais, revogação e equipe', async ({ browser }) => {
  mkdirSync(evidence, { recursive: true })
  const owner = await openRole(browser, 'brasea.dev', required('BRASEA_DEV_USER_PASSWORD'))
  const manager = await openRole(browser, 'brasea.gestor', required('BRASEA_MANAGER_USER_PASSWORD'))
  const cashier = await openRole(browser, 'brasea.caixa', required('BRASEA_CASHIER_USER_PASSWORD'))
  const kitchen = await openRole(
    browser,
    'brasea.kitchen',
    required('BRASEA_KITCHEN_USER_PASSWORD'),
  )

  const managerId = await profileId(manager.page)
  const cashierId = await profileId(cashier.page)
  const kitchenId = await profileId(kitchen.page)

  await ensureMember(owner.page, cashierId, 'CASHIER', [CENTRO], 'rbac-live-cashier-01')
  const managerMember = await assign(
    owner.page,
    managerId,
    'MANAGER',
    [CENTRO],
    'rbac-live-manager-01',
  )
  await assign(owner.page, kitchenId, 'KITCHEN', [NORTE], 'rbac-live-kitchen-01')

  const cashierContext = await api(
    cashier.page,
    'GET',
    `/api/v1/identity/organizations/${ORG}/units/${CENTRO}/context`,
  )
  expect(cashierContext.status).toBe(200)
  expect(cashierContext.text).toContain('pos.access')
  expect(cashierContext.text).not.toContain('membership.read')
  const kitchenContext = await api(
    kitchen.page,
    'GET',
    `/api/v1/identity/organizations/${ORG}/units/${NORTE}/context`,
  )
  expect(kitchenContext.status).toBe(200)
  expect(kitchenContext.text).toContain('kitchen.access')
  expect(kitchenContext.text).not.toContain('pos.access')
  expect(
    (await api(manager.page, 'GET', `/api/v1/identity/organizations/${ORG}/units/${NORTE}/context`))
      .status,
  ).toBe(404)
  expect(
    (await api(cashier.page, 'GET', `/api/v1/identity/organizations/${ORG}/units/${NORTE}/context`))
      .status,
  ).toBe(404)
  expect(
    (
      await api(
        kitchen.page,
        'GET',
        `/api/v1/identity/organizations/${ORG}/units/${CENTRO}/context`,
      )
    ).status,
  ).toBe(404)
  expect(
    (await api(cashier.page, 'GET', `/api/v1/identity/organizations/${OTHER_ORG}/context`)).status,
  ).toBe(404)
  expect(
    (
      await api(
        manager.page,
        'POST',
        `/api/v1/identity/organizations/${ORG}/members`,
        {
          userProfileId: cashierId,
          role: 'MANAGER',
          unitIds: [CENTRO],
        },
        'rbac-live-manager-no',
      )
    ).status,
  ).toBe(403)

  const units = await api(owner.page, 'GET', `/api/v1/identity/organizations/${ORG}/units`)
  expect(units.status, units.text.slice(0, 180)).toBe(200)
  await owner.page.goto('/app/settings/team')
  await expect(owner.page.getByRole('heading', { name: 'Equipe e acessos' })).toBeVisible()
  await expect(owner.page.getByRole('link', { name: 'Equipe' })).toBeVisible()
  await shot(owner.page, 'nav-owner-desktop-1440.png')
  await shot(owner.page, 'team-light-desktop-1440.png')
  await owner.page.getByLabel('Buscar').fill('Caixa')
  await owner.page.getByLabel('Filtrar por papel').selectOption('CASHIER')
  await shot(owner.page, 'team-filters.png')
  await owner.page.getByLabel('Buscar').fill('')
  await owner.page.getByLabel('Filtrar por papel').selectOption('ALL')
  await owner.page.getByRole('button', { name: 'Ativar tema escuro' }).click()
  await shot(owner.page, 'team-dark-desktop-1440.png')
  await owner.page.getByRole('button', { name: 'Ativar tema claro' }).click()

  const cashierRow = owner.page
    .getByRole('listitem')
    .filter({ hasText: 'Caixa de desenvolvimento' })
  await cashierRow.getByRole('button', { name: 'Editar acesso' }).click()
  const dialog = owner.page.getByRole('dialog', { name: 'Editar acesso' })
  await expect(dialog.getByLabel('Gestor')).toBeVisible()
  await expect(dialog.getByLabel('Proprietário')).toHaveCount(0)
  await shot(owner.page, 'edit-modal-roles.png')
  await dialog.getByLabel('Unidade Aurora Norte').check()
  await shot(owner.page, 'edit-modal-units.png')
  await dialog.getByRole('button', { name: 'Cancelar' }).click()

  await cashierRow.getByRole('button', { name: 'Suspender' }).click()
  const confirm = owner.page.getByRole('dialog', { name: 'Suspender vínculo' })
  await shot(owner.page, 'suspend-confirm.png')
  await confirm.getByRole('button', { name: 'Suspender' }).click()
  await expect(cashierRow.getByText('Suspenso')).toBeVisible()
  await shot(owner.page, 'team-suspended.png')

  expect(
    (await api(cashier.page, 'GET', `/api/v1/identity/organizations/${ORG}/context`)).status,
  ).toBe(404)
  await cashier.page.goto('/app/settings/team')
  await expect(cashier.page.getByRole('heading', { name: 'Acesso indisponível' })).toBeVisible()
  await expect(cashier.page.getByRole('link', { name: 'Equipe' })).toHaveCount(0)
  await shot(cashier.page, 'access-denied-cashier.png')
  await shot(cashier.page, 'nav-cashier.png')

  await owner.page.getByRole('button', { name: 'Reativar' }).click()
  await owner.page
    .getByRole('dialog', { name: 'Reativar vínculo' })
    .getByRole('button', { name: 'Reativar' })
    .click()
  await expect
    .poll(
      async () =>
        (
          await api(
            cashier.page,
            'GET',
            `/api/v1/identity/organizations/${ORG}/units/${CENTRO}/context`,
          )
        ).status,
    )
    .toBe(200)

  const cashierNow = await memberByProfile(owner.page, cashierId)
  const changed = await api(
    owner.page,
    'PATCH',
    `/api/v1/identity/organizations/${ORG}/members/${cashierNow.id}`,
    {
      role: 'KITCHEN',
      status: 'ACTIVE',
      unitIds: [NORTE],
    },
    undefined,
    `"${cashierNow.version}"`,
  )
  expect(changed.status).toBe(200)
  const next = await api(
    cashier.page,
    'GET',
    `/api/v1/identity/organizations/${ORG}/units/${NORTE}/context`,
  )
  expect(next.status).toBe(200)
  expect(next.text).toContain('kitchen.access')
  expect(next.text).not.toContain('pos.access')
  expect(
    (
      await api(
        cashier.page,
        'GET',
        `/api/v1/identity/organizations/${ORG}/units/${CENTRO}/context`,
      )
    ).status,
  ).toBe(404)
  const restored = await api(
    owner.page,
    'PATCH',
    `/api/v1/identity/organizations/${ORG}/members/${cashierNow.id}`,
    {
      role: 'CASHIER',
      status: 'ACTIVE',
      unitIds: [CENTRO],
    },
    undefined,
    `"${cashierNow.version + 1}"`,
  )
  expect(restored.status).toBe(200)

  const anonymous = await browser.newContext()
  const guest = await anonymous.newPage()
  await guest.goto('/login')
  expect((await api(guest, 'GET', `/api/v1/identity/organizations/${ORG}/members`)).status).toBe(
    401,
  )
  await anonymous.close()
  expect(
    (
      await api(
        owner.page,
        'POST',
        `/api/v1/identity/organizations/${ORG}/members`,
        {
          userProfileId: cashierId,
          role: 'OWNER',
          unitIds: [CENTRO],
        },
        'rbac-live-owner-deny',
      )
    ).status,
  ).toBe(400)
  const ownerRow = await memberByRole(owner.page, 'OWNER')
  expect(
    (
      await api(
        owner.page,
        'PATCH',
        `/api/v1/identity/organizations/${ORG}/members/${ownerRow.id}`,
        {
          role: 'MANAGER',
          status: 'SUSPENDED',
          unitIds: [CENTRO],
        },
        undefined,
        `"${ownerRow.version}"`,
      )
    ).status,
  ).toBe(400)
  expect(
    (
      await api(
        owner.page,
        'PATCH',
        `/api/v1/identity/organizations/${ORG}/members/${managerMember.id}`,
        {
          role: 'MANAGER',
          status: 'ACTIVE',
          unitIds: [CENTRO],
          userProfileId: cashierId,
        },
        undefined,
        `"${managerMember.version}"`,
      )
    ).status,
  ).toBe(400)
  expect(
    (
      await api(
        cashier.page,
        'GET',
        `/api/v1/identity/organizations/${ORG}/context`,
        undefined,
        undefined,
        undefined,
        {
          'X-Organization-Id': OTHER_ORG,
          'X-User-Id': managerId,
          'X-Unit-Id': NORTE,
        },
      )
    ).text,
  ).toContain('"role":"CASHIER"')
  expect(
    (
      await api(
        owner.page,
        'PATCH',
        `/api/v1/identity/organizations/${ORG}/members/${managerMember.id}`,
        {
          role: 'MANAGER',
          status: 'ACTIVE',
          unitIds: [CENTRO],
        },
      )
    ).status,
  ).toBe(428)
  expect(
    (
      await api(
        owner.page,
        'PATCH',
        `/api/v1/identity/organizations/${ORG}/members/${managerMember.id}`,
        {
          role: 'MANAGER',
          status: 'ACTIVE',
          unitIds: ['2307c471-faaa-4260-a4df-1cd0789da01e'],
        },
        undefined,
        `"${managerMember.version}"`,
      )
    ).status,
  ).toBe(404)
  expect(
    (
      await api(
        owner.page,
        'PATCH',
        `/api/v1/identity/organizations/${ORG}/members/${managerMember.id}`,
        {
          role: 'MANAGER',
          status: 'ACTIVE',
          unitIds: [CENTRO],
        },
        undefined,
        '"99"',
      )
    ).status,
  ).toBe(412)
  const withoutCsrf = await owner.page.evaluate(async (path) => {
    const response = await fetch(path, {
      method: 'PATCH',
      credentials: 'include',
      headers: {
        'Content-Type': 'application/json',
        'If-Match': '"0"',
        Accept: 'application/json',
      },
      body: JSON.stringify({
        role: 'MANAGER',
        status: 'ACTIVE',
        unitIds: ['22222222-2222-4222-8222-222222222222'],
      }),
    })
    return response.status
  }, `/api/v1/identity/organizations/${ORG}/members/${managerMember.id}`)
  expect(withoutCsrf).toBe(403)

  await manager.page.goto('/app/workspace')
  await expect(manager.page.getByRole('link', { name: 'Empresa' })).toHaveCount(0)
  await shot(manager.page, 'nav-manager.png')
  await kitchen.page.goto('/app/settings/team')
  await expect(kitchen.page.getByRole('heading', { name: 'Acesso indisponível' })).toBeVisible()
  await shot(kitchen.page, 'nav-kitchen.png')

  await owner.page.setViewportSize({ width: 390, height: 844 })
  await owner.page.goto('/app/settings/team')
  await expect(owner.page.getByRole('heading', { name: 'Equipe e acessos' })).toBeVisible()
  await shot(owner.page, 'team-mobile-390.png')
  await owner.page.setViewportSize({ width: 768, height: 1024 })
  await shot(owner.page, 'team-tablet-768.png')
  await owner.page.setViewportSize({ width: 320, height: 700 })
  await shot(owner.page, 'team-mobile-320.png')
  const overflow = await owner.page.evaluate(
    () => document.documentElement.scrollWidth > document.documentElement.clientWidth + 1,
  )
  expect(overflow).toBe(false)
  for (const [width, height] of [
    [1920, 1080],
    [1366, 768],
    [1024, 768],
    [375, 667],
  ] as const) {
    await owner.page.setViewportSize({ width, height })
    await shot(owner.page, `team-${width}x${height}.png`)
    const wide = await owner.page.evaluate(
      () => document.documentElement.scrollWidth > document.documentElement.clientWidth + 1,
    )
    expect(wide, `${width}x${height}`).toBe(false)
  }

  await owner.page.setViewportSize({ width: 1440, height: 900 })
  await owner.page.goto('/app/settings/team')
  const light = await new AxeBuilder({ page: owner.page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'])
    .analyze()
  expect(light.violations.map((item) => item.id)).toEqual([])
  await owner.page.getByRole('button', { name: 'Ativar tema escuro' }).click()
  const dark = await new AxeBuilder({ page: owner.page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'])
    .analyze()
  expect(dark.violations.map((item) => item.id)).toEqual([])

  await owner.context.close()
  await manager.context.close()
  await cashier.context.close()
  await kitchen.context.close()
})

async function openRole(browser: Browser, username: string, password: string) {
  const context = await browser.newContext()
  const page = await context.newPage()
  await page.goto('/login')
  await page.getByRole('link', { name: 'Acessar com segurança' }).click()
  await page.locator('#username').fill(username)
  await page.locator('#password').fill(password)
  await page.locator('#kc-login').click()
  await page.waitForURL(/\/app(\/|$)/)
  await expect(page.getByRole('button', { name: /Menu do perfil/ })).toBeVisible()
  return { context, page }
}

async function profileId(page: Page) {
  let result = await api(page, 'GET', '/api/v1/identity/profiles/me')
  if (result.status === 404) result = await api(page, 'PUT', '/api/v1/identity/profiles/me')
  expect(result.status === 200 || result.status === 201, result.text).toBe(true)
  return JSON.parse(result.text).id as string
}

async function ensureMember(
  page: Page,
  userProfileId: string,
  role: string,
  unitIds: string[],
  key: string,
) {
  const current = await assign(page, userProfileId, role, unitIds, key)
  const listed = await memberByProfile(page, userProfileId)
  if (listed.role === role && listed.status === 'ACTIVE' && sameUnits(listed.unitIds, unitIds))
    return listed
  const updated = await api(
    page,
    'PATCH',
    `/api/v1/identity/organizations/${ORG}/members/${current.id}`,
    {
      role,
      status: 'ACTIVE',
      unitIds,
    },
    undefined,
    `"${listed.version}"`,
  )
  expect(updated.status).toBe(200)
  return JSON.parse(updated.text) as {
    id: string
    version: number
    role: string
    status: string
    unitIds: string[]
  }
}

function sameUnits(left: string[] | undefined, right: string[]) {
  return [...(left ?? [])].sort().join() === [...right].sort().join()
}

async function assign(
  page: Page,
  userProfileId: string,
  role: string,
  unitIds: string[],
  key: string,
) {
  const created = await api(
    page,
    'POST',
    `/api/v1/identity/organizations/${ORG}/members`,
    { userProfileId, role, unitIds },
    key,
  )
  if (created.status === 201) return JSON.parse(created.text) as { id: string; version: number }
  const listed = await api(page, 'GET', `/api/v1/identity/organizations/${ORG}/members`)
  expect(listed.status).toBe(200)
  const found = (
    JSON.parse(listed.text) as Array<{ id: string; profileId: string; version: number }>
  ).find((item) => item.profileId === userProfileId)
  expect(found).toBeTruthy()
  return found!
}

async function memberByProfile(page: Page, profileId: string) {
  const listed = await api(page, 'GET', `/api/v1/identity/organizations/${ORG}/members`)
  const found = (
    JSON.parse(listed.text) as Array<{
      id: string
      profileId: string
      version: number
      role: string
      status: string
      unitIds: string[]
    }>
  ).find((item) => item.profileId === profileId)
  expect(found).toBeTruthy()
  return found!
}

async function memberByRole(page: Page, role: string) {
  const listed = await api(page, 'GET', `/api/v1/identity/organizations/${ORG}/members`)
  const found = (
    JSON.parse(listed.text) as Array<{ id: string; role: string; version: number }>
  ).find((item) => item.role === role)
  expect(found).toBeTruthy()
  return found!
}

async function api(
  page: Page,
  method: string,
  path: string,
  body?: unknown,
  idempotencyKey?: string,
  ifMatch?: string,
  extraHeaders?: Record<string, string>,
) {
  return page.evaluate(
    async ({ method, path, body, idempotencyKey, ifMatch, extraHeaders }) => {
      let csrf: string
      try {
        csrf =
          document.cookie
            .split('; ')
            .find((item) => item.startsWith('XSRF-TOKEN='))
            ?.slice('XSRF-TOKEN='.length) ?? ''
      } catch {
        csrf = ''
      }
      const headers: Record<string, string> = {
        Accept: 'application/json',
        ...(extraHeaders ?? {}),
      }
      if (method !== 'GET') headers['X-XSRF-TOKEN'] = decodeURIComponent(csrf ?? '')
      if (body !== undefined) headers['Content-Type'] = 'application/json'
      if (idempotencyKey) headers['Idempotency-Key'] = idempotencyKey
      if (ifMatch) headers['If-Match'] = ifMatch
      const response = await fetch(path, {
        method,
        credentials: 'include',
        headers,
        body: body === undefined ? undefined : JSON.stringify(body),
      })
      return { status: response.status, text: await response.text() }
    },
    { method, path, body, idempotencyKey, ifMatch, extraHeaders },
  )
}

async function shot(page: Page, name: string) {
  await capture(page, path.join(evidence, name))
}

function required(name: string) {
  const value = process.env[name]
  if (!value) throw new Error(`Variável ${name} ausente.`)
  return value
}
