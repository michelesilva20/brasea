import { execSync } from 'node:child_process'
import { mkdirSync } from 'node:fs'
import path from 'node:path'
import AxeBuilder from '@axe-core/playwright'
import { expect, test, type Browser, type Page } from '@playwright/test'
import { capture, settle } from './support/evidence.ts'

/**
 * ENG-014 — ensaio ao vivo do catálogo: Keycloak, gateway (sessão BFF + CSRF + TokenRelay),
 * identity-service (decisão) e operations-service (PostgreSQL com RLS). Sem fixtures no
 * frontend: tudo o que aparece vem da API real. Dados sintéticos com sufixo do ensaio.
 */
const live = process.env['BRASEA_LIVE_CATALOG'] === 'true'
const evidence = path.resolve('docs/engineering/evidence/BRASEA-ENG-014')
const run = Date.now().toString(36).toUpperCase()
const ORGANIZATION = 'Casa Aurora Editada'

test.skip(!live, 'Ensaio ao vivo desligado.')
test.describe.configure({ mode: 'serial' })

const shots: string[] = []
async function shot(page: Page, name: string, fullPage = true) {
  shots.push(name)
  // A captura espera as animações de entrada: registra a cor final, não um quadro intermediário.
  await capture(page, path.join(evidence, `${name}.png`), { fullPage })
}

async function axe(page: Page, label: string) {
  // Espera as animações de entrada terminarem: o axe mede a cor final, não um quadro intermediário.
  await settle(page)
  const result = await new AxeBuilder({ page }).analyze()
  expect(
    result.violations.map(
      (item) =>
        `${item.id}: ${item.nodes.map((node) => `${node.target.join(' ')} ${node.failureSummary ?? ''}`).join(' | ')}`,
    ),
    label,
  ).toEqual([])
}

test('ciclo real de produto do OWNER, papéis, isolamento e falhas', async ({ browser }) => {
  mkdirSync(evidence, { recursive: true })
  const categoryName = `E2E Grelhados ${run}`
  const productName = `E2E Costela ${run}`
  const sku = `E2E-${run}`

  // 1–3. OWNER autentica no Keycloak e abre Management a partir do Workspace.
  const owner = await openRole(browser, 'brasea.dev', required('BRASEA_DEV_USER_PASSWORD'))
  const page = owner.page
  await chooseOrganization(page)
  await page.goto('/app/workspace')
  const management = page.getByRole('link', { name: /Management/ }).first()
  await expect(management).toBeVisible()
  await shot(page, 'workspace-management-disponivel')
  await management.click()
  await expect(page).toHaveURL(/\/app\/management\/products/)
  await expect(page.getByRole('heading', { level: 1, name: 'Produtos' })).toBeVisible()

  // 4–6. Categoria sintética persistida.
  await page.getByRole('link', { name: 'Categorias', exact: true }).click()
  await expect(page.getByRole('heading', { level: 1, name: 'Categorias' })).toBeVisible()
  await page.getByRole('button', { name: 'Nova categoria' }).click()
  const categoryDialog = page.getByRole('dialog', { name: 'Nova categoria' })
  await categoryDialog.getByLabel(/^Nome/).fill(categoryName)
  await categoryDialog.getByLabel(/^Descrição/).fill('Categoria sintética do ensaio ENG-014.')
  await shot(page, 'modal-categoria', false)
  await axe(page, 'modal categoria')
  await categoryDialog.getByRole('button', { name: 'Criar categoria' }).click()
  await expect(page.getByText('Categoria criada')).toBeVisible()
  await expect(page.getByRole('heading', { name: categoryName })).toBeVisible()
  await page.reload()
  await expect(page.getByRole('heading', { name: categoryName })).toBeVisible()
  await shot(page, 'categorias-light')
  await axe(page, 'categorias claro')

  // 7–9. Produto sintético persistido.
  await page.getByRole('link', { name: 'Produtos', exact: true }).click()
  await page.getByRole('button', { name: 'Novo produto' }).click()
  const productDialog = page.getByRole('dialog', { name: 'Novo produto' })
  await productDialog.getByLabel(/^Nome/).fill(productName)
  await productDialog.getByLabel(/^SKU/).fill(sku.toLowerCase())
  await productDialog.getByLabel(/^Preço base/).fill('45,90')
  await productDialog.getByLabel(/^Categoria/).selectOption({ label: categoryName })
  await shot(page, 'modal-novo-produto', false)
  await axe(page, 'modal produto')
  await productDialog.getByRole('button', { name: 'Criar produto' }).click()
  await expect(page.getByText('Produto criado')).toBeVisible()
  const row = page.getByRole('row', { name: new RegExp(productName) })
  await expect(row).toBeVisible()
  await expect(row).toContainText(sku)
  await expect(row).toContainText('45,90')

  // 10. Consulta direta pela API do gateway.
  const created = await apiJson(page, `products?search=${sku}&status=ALL`)
  const productId = (created.body.items as Array<{ id: string; sku: string }>).find(
    (item) => item.sku === sku,
  )!.id
  const organizationId = (created.body.items as Array<{ organizationId: string }>)[0]!
    .organizationId
  const single = await page.request.get(
    `/api/v1/operations/organizations/${organizationId}/products/${productId}`,
  )
  expect(single.status()).toBe(200)
  expect(single.headers()['etag']).toBe('"0"')

  // 11–13. Busca por nome e SKU, filtro de categoria.
  const search = page.getByLabel('Buscar por nome ou SKU')
  await search.fill(productName)
  await expect(page.getByRole('row')).toHaveCount(2)
  await shot(page, 'pesquisa-nome')
  await search.fill(sku)
  await expect(page.getByRole('row')).toHaveCount(2)
  await search.fill('')
  await page.getByLabel('Categoria', { exact: true }).selectOption({ label: categoryName })
  await expect(page.getByRole('row', { name: new RegExp(productName) })).toBeVisible()
  await shot(page, 'filtro-categoria')
  await axe(page, 'produtos filtros')

  // 14. Tabela ↔ cards.
  await page.getByRole('button', { name: 'Cards' }).click()
  await expect(page.getByRole('list', { name: 'Produtos em cards' })).toContainText(productName)
  await shot(page, 'produtos-cards-light')
  await axe(page, 'cards claro')
  await page.getByRole('button', { name: 'Tabela' }).click()
  await shot(page, 'produtos-tabela-light')

  // 15–17. Edição de preço com If-Match e persistência após recarregar.
  await page.getByRole('button', { name: `Editar ${productName}` }).click()
  const edit = page.getByRole('dialog', { name: 'Editar produto' })
  await edit.getByLabel(/^Preço base/).fill('52,30')
  await shot(page, 'modal-edicao', false)
  await edit.getByRole('button', { name: 'Salvar alterações' }).click()
  await expect(page.getByText('Produto atualizado')).toBeVisible()
  await page.reload()
  await page.getByLabel('Categoria', { exact: true }).selectOption({ label: categoryName })
  await expect(page.getByRole('row', { name: new RegExp(productName) })).toContainText('52,30')

  // Conflito real: versão antiga recusada pelo servidor (412), sem sobrescrever.
  const stale = await mutate(page, 'PATCH', `products/${productId}`, organizationId, {
    headers: { 'If-Match': '"0"' },
    data: { name: 'Sobrescrita indevida' },
  })
  expect(stale.status()).toBe(412)

  // 18–20. Arquivar, consultar arquivados, reativar.
  await page.getByRole('button', { name: `Arquivar ${productName}` }).click()
  const confirm = page.getByRole('dialog', { name: 'Arquivar produto' })
  await expect(confirm).toContainText('Nada é excluído')
  await shot(page, 'arquivamento-confirmacao', false)
  await axe(page, 'confirmação')
  await confirm.getByRole('button', { name: 'Arquivar' }).click()
  await expect(page.getByText('Produto arquivado')).toBeVisible()
  await page.getByLabel('Status', { exact: true }).selectOption('ARCHIVED')
  await expect(page.getByRole('row', { name: new RegExp(productName) })).toContainText('Arquivado')
  await shot(page, 'produtos-arquivados')
  await page.getByRole('button', { name: `Reativar ${productName}` }).click()
  await page
    .getByRole('dialog', { name: 'Reativar produto' })
    .getByRole('button', { name: 'Reativar' })
    .click()
  await expect(page.getByText('Produto reativado')).toBeVisible()

  // Categoria em uso: o servidor recusa arquivar (409 CATEGORY_IN_USE).
  const categories = await apiJson(
    page,
    `categories?status=ALL&search=${encodeURIComponent(categoryName)}`,
  )
  const category = (categories.body.items as Array<{ id: string; version: number }>)[0]!
  const inUse = await mutate(page, 'POST', `categories/${category.id}/archive`, organizationId, {
    headers: { 'If-Match': `"${category.version}"` },
  })
  expect(inUse.status()).toBe(409)
  expect(((await inUse.json()) as { code: string }).code).toBe('CATEGORY_IN_USE')

  // Tema escuro, axe e viewports.
  await page.getByLabel('Status', { exact: true }).selectOption('ACTIVE')
  await page.getByRole('button', { name: 'Ativar tema escuro' }).click()
  await shot(page, 'produtos-tabela-dark')
  await axe(page, 'produtos escuro')
  await page.getByRole('button', { name: 'Cards' }).click()
  await shot(page, 'produtos-cards-dark')
  await axe(page, 'cards escuro')
  await page.getByRole('link', { name: 'Categorias', exact: true }).click()
  await expect(page.getByRole('heading', { name: categoryName })).toBeVisible()
  await shot(page, 'categorias-dark')
  await axe(page, 'categorias escuro')
  await page.getByRole('button', { name: 'Ativar tema claro' }).click()
  await page.getByRole('link', { name: 'Produtos', exact: true }).click()
  await page.getByRole('button', { name: 'Tabela' }).click()
  for (const viewport of [
    { width: 1920, height: 1080, name: 'desktop-1920' },
    { width: 1440, height: 900, name: 'desktop-1440' },
    { width: 1366, height: 768, name: 'notebook-1366' },
    { width: 1024, height: 768, name: 'tablet-1024' },
    { width: 768, height: 1024, name: 'tablet-768' },
    { width: 390, height: 844, name: 'mobile-390' },
    { width: 375, height: 667, name: 'mobile-375' },
    { width: 320, height: 700, name: 'mobile-320' },
  ]) {
    await page.setViewportSize({ width: viewport.width, height: viewport.height })
    await expect(page.getByRole('heading', { level: 1, name: 'Produtos' })).toBeVisible()
    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth > document.documentElement.clientWidth + 1,
    )
    expect(overflow, viewport.name).toBe(false)
    await shot(page, `produtos-${viewport.name}`)
  }
  await page.setViewportSize({ width: 1440, height: 900 })

  // Teclado: o modal prende o foco e devolve ao botão.
  const newButton = page.getByRole('button', { name: 'Novo produto' })
  await newButton.focus()
  await page.keyboard.press('Enter')
  await expect(page.getByRole('dialog', { name: 'Novo produto' })).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(newButton).toBeFocused()

  // Estado vazio real (busca sem resultado).
  await page.getByLabel('Buscar por nome ou SKU').fill(`sem-resultado-${run}`)
  await expect(page.getByText('Nenhum produto corresponde aos filtros')).toBeVisible()
  await shot(page, 'estado-vazio')
  await page.getByLabel('Buscar por nome ou SKU').fill('')

  // 21–23. Logout, novo login, persistência.
  await page.getByRole('button', { name: /Menu do perfil/ }).click()
  await page.getByRole('button', { name: 'Sair' }).click()
  await expect(page.getByRole('heading', { name: 'Bem-vindo à sua operação.' })).toBeVisible()
  await owner.context.close()
  const again = await openRole(browser, 'brasea.dev', required('BRASEA_DEV_USER_PASSWORD'))
  await chooseOrganization(again.page)
  await again.page.goto('/app/management/products')
  await again.page.getByLabel('Buscar por nome ou SKU').fill(sku)
  await expect(again.page.getByRole('row', { name: new RegExp(productName) })).toContainText(
    '52,30',
  )

  // 24. Auditoria (verificada pelo banco no relatório; aqui, a versão confirma 4 mudanças).
  const after = await again.page.request.get(
    `/api/v1/operations/organizations/${organizationId}/products/${productId}`,
  )
  expect(after.status()).toBe(200)
  expect(after.headers()['etag']).toBe('"3"')

  // Papéis.
  const manager = await openRole(browser, 'brasea.gestor', required('BRASEA_MANAGER_USER_PASSWORD'))
  await manager.page.goto('/app/workspace')
  await expect(manager.page.getByRole('link', { name: /Management/ }).first()).toBeVisible()
  await manager.page.goto('/app/management/products')
  await manager.page.getByLabel('Buscar por nome ou SKU').fill(sku)
  await expect(manager.page.getByRole('row', { name: new RegExp(productName) })).toBeVisible()
  await expect(manager.page.getByRole('button', { name: 'Novo produto' })).toHaveCount(0)
  await expect(manager.page.getByRole('button', { name: `Editar ${productName}` })).toHaveCount(0)
  await shot(manager.page, 'manager-somente-leitura')
  await axe(manager.page, 'manager')
  const unitId = await assignedUnit(manager.page, organizationId)
  const managerWrite = await mutate(
    manager.page,
    'POST',
    `products?unitId=${unitId}`,
    organizationId,
    {
      headers: { 'Idempotency-Key': `e2e-manager-${run}-000000` },
      data: {
        name: 'Tentativa',
        sku: `MGR-${run}`,
        categoryId: category.id,
        basePrice: { amount: '1.00', currency: 'BRL' },
      },
    },
  )
  expect(managerWrite.status()).toBe(403)
  const managerPatch = await mutate(
    manager.page,
    'PATCH',
    `products/${productId}?unitId=${unitId}`,
    organizationId,
    {
      headers: { 'If-Match': '"3"' },
      data: { name: 'Alterado pelo gestor' },
    },
  )
  expect(managerPatch.status()).toBe(403)

  for (const [username, secret] of [
    ['brasea.caixa', 'BRASEA_CASHIER_USER_PASSWORD'],
    ['brasea.kitchen', 'BRASEA_KITCHEN_USER_PASSWORD'],
  ] as const) {
    const role = await openRole(browser, username, required(secret))
    await role.page.goto('/app/management/products')
    await expect(role.page.getByText('Acesso indisponível')).toBeVisible()
    const roleUnit = await assignedUnit(role.page, organizationId)
    const denied = await role.page.request.get(
      `/api/v1/operations/organizations/${organizationId}/products?unitId=${roleUnit}`,
    )
    expect(denied.status(), username).toBe(403)
    await shot(role.page, `${username.replace('brasea.', '')}-sem-catalogo`)
    await role.context.close()
  }

  // Revogação com sessão ativa: suspende o gestor, a próxima chamada falha; reativa.
  const members = await again.page.request.get(
    `/api/v1/identity/organizations/${organizationId}/members`,
  )
  const gestor = (
    (await members.json()) as Array<{
      id: string
      displayName: string
      role: string
      version: number
      unitIds: string[]
      status: string
    }>
  ).find((member) => member.role === 'MANAGER')!
  const suspend = await mutate(again.page, 'PATCH', '', organizationId, {
    url: `/api/v1/identity/organizations/${organizationId}/members/${gestor.id}`,
    headers: { 'If-Match': `"${gestor.version}"` },
    data: { role: 'MANAGER', status: 'SUSPENDED', unitIds: gestor.unitIds },
  })
  expect(suspend.status()).toBe(200)
  const revoked = await manager.page.request.get(
    `/api/v1/operations/organizations/${organizationId}/products?unitId=${unitId}`,
  )
  expect(revoked.status()).toBe(403)
  await manager.page.reload()
  await expect(
    manager.page.getByText(/Acesso indisponível|Acesso ao catálogo indisponível/),
  ).toBeVisible()
  await shot(manager.page, 'manager-revogado')
  const suspended = (await suspend.json()) as { version: number }
  const restore = await mutate(again.page, 'PATCH', '', organizationId, {
    url: `/api/v1/identity/organizations/${organizationId}/members/${gestor.id}`,
    headers: { 'If-Match': `"${suspended.version}"` },
    data: { role: 'MANAGER', status: 'ACTIVE', unitIds: gestor.unitIds },
  })
  expect(restore.status()).toBe(200)
  const restored = await manager.page.request.get(
    `/api/v1/operations/organizations/${organizationId}/products?unitId=${unitId}`,
  )
  expect(restored.status()).toBe(200)
  await manager.context.close()

  // Segunda organização real sintética (Casa Isolada).
  const isolated = await openRole(
    browser,
    'brasea.isolada',
    required('BRASEA_ISOLATION_USER_PASSWORD'),
  )
  await isolated.page.goto('/app/workspace')
  const isolatedOrg = await isolated.page.evaluate(() =>
    window.localStorage.getItem('brasea.organization'),
  )
  expect(isolatedOrg).not.toBe(organizationId)
  const crossList = await isolated.page.request.get(
    `/api/v1/operations/organizations/${organizationId}/products`,
  )
  expect(crossList.status()).toBe(403)
  const crossItem = await isolated.page.request.get(
    `/api/v1/operations/organizations/${isolatedOrg}/products/${productId}`,
  )
  expect(crossItem.status()).toBe(404)
  const ownList = await isolated.page.request.get(
    `/api/v1/operations/organizations/${isolatedOrg}/products?status=ALL&search=${sku}`,
  )
  expect(ownList.status()).toBe(200)
  expect(((await ownList.json()) as { totalElements: number }).totalElements).toBe(0)
  const stolen = await mutate(isolated.page, 'POST', 'products', isolatedOrg!, {
    headers: { 'Idempotency-Key': `e2e-isolated-${run}-0000000` },
    data: {
      name: 'Invasão',
      sku: `INV-${run}`,
      categoryId: category.id,
      basePrice: { amount: '1.00', currency: 'BRL' },
    },
  })
  expect(stolen.status()).toBe(404)
  expect(((await stolen.json()) as { code: string }).code).toBe('CATEGORY_NOT_FOUND')
  const crossPatch = await mutate(isolated.page, 'PATCH', `products/${productId}`, isolatedOrg!, {
    headers: { 'If-Match': '"3"' },
    data: { name: 'Invadido' },
  })
  expect(crossPatch.status()).toBe(404)
  const forgedActor = await isolated.page.request.get(
    `/api/v1/operations/organizations/${organizationId}/products`,
    { headers: { 'Brasea-Actor-Token': 'forjado', 'X-Organization-Id': organizationId } },
  )
  expect(forgedActor.status()).toBe(403)
  const noCsrf = await isolated.page.request.post(
    `/api/v1/operations/organizations/${isolatedOrg}/products`,
    {
      data: { name: 'Sem CSRF' },
    },
  )
  expect(noCsrf.status()).toBe(403)
  await isolated.context.close()

  // Identity indisponível: fail-closed real, nada é gravado; depois o serviço volta.
  if (process.env['BRASEA_LIVE_IDENTITY_RESTART'] === 'true') {
    stopIdentity()
    const down = await again.page.request.get(
      `/api/v1/operations/organizations/${organizationId}/products`,
    )
    expect(down.status()).toBe(503)
    expect(((await down.json()) as { code: string }).code).toBe('IDENTITY_UNAVAILABLE')
    await again.page.reload()
    await expect(
      again.page
        .getByText(
          /Catálogo indisponível|Não foi possível consultar as organizações|Carregando o contexto autorizado/,
        )
        .first(),
    ).toBeVisible()
    await expect(again.page.getByRole('table')).toHaveCount(0)
    await shot(again.page, 'identity-indisponivel')
    // O retorno do identity-service é feito e verificado fora do ensaio (relatório).
  }
  await again.context.close()
  console.log(
    `ENG-014 evidências: ${shots.length} capturas; produto ${productId}; organização ${organizationId}`,
  )
})

async function assignedUnit(page: Page, organizationId: string) {
  const context = await page.request.get(`/api/v1/identity/organizations/${organizationId}/context`)
  expect(context.status()).toBe(200)
  return ((await context.json()) as { unitIds: string[] }).unitIds[0] ?? ''
}

async function apiJson(page: Page, suffix: string) {
  const organizationId = await page.evaluate(() =>
    window.localStorage.getItem('brasea.organization'),
  )
  const response = await page.request.get(
    `/api/v1/operations/organizations/${organizationId}/${suffix}`,
  )
  expect(response.status(), suffix).toBe(200)
  return { body: (await response.json()) as Record<string, unknown> }
}

async function mutate(
  page: Page,
  method: 'POST' | 'PATCH',
  suffix: string,
  organizationId: string,
  options: { headers?: Record<string, string>; data?: unknown; url?: string },
) {
  const cookies = await page.context().cookies()
  const csrf = cookies.find((cookie) => cookie.name === 'XSRF-TOKEN')?.value ?? ''
  const url = options.url ?? `/api/v1/operations/organizations/${organizationId}/${suffix}`
  return page.request.fetch(url, {
    method,
    headers: { 'X-XSRF-TOKEN': csrf, 'Content-Type': 'application/json', ...options.headers },
    data: options.data === undefined ? undefined : JSON.stringify(options.data),
  })
}

async function chooseOrganization(page: Page) {
  await page.goto('/app/workspace')
  const selector = page.getByLabel('Organização')
  await expect(selector).toBeVisible()
  const current = await selector.evaluate((element) =>
    element instanceof HTMLSelectElement
      ? (element.selectedOptions[0]?.textContent ?? '')
      : (element.textContent ?? ''),
  )
  if (!current.includes(ORGANIZATION)) {
    await selector.selectOption({ label: ORGANIZATION })
  }
  await expect(page.getByRole('heading', { level: 1, name: /Olá,/ })).toBeVisible()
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

function stopIdentity() {
  execSync(
    'powershell -NoProfile -Command "Get-NetTCPConnection -State Listen -LocalPort 8081 | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }"',
    { stdio: 'ignore' },
  )
}
