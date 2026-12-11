import { execSync } from 'node:child_process'
import { mkdirSync } from 'node:fs'
import path from 'node:path'
import AxeBuilder from '@axe-core/playwright'
import { expect, test, type Browser, type Page } from '@playwright/test'
import { capture, settle } from './support/evidence.ts'

/**
 * ENG-015 — ensaio ao vivo de ingredientes: Keycloak, gateway (sessão BFF + CSRF + TokenRelay),
 * identity-service (decisão contextual) e operations-service (PostgreSQL com RLS). Sem fixtures no
 * frontend: tudo o que aparece vem da API real. Dados sintéticos com sufixo do ensaio.
 */
const live = process.env['BRASEA_LIVE_INGREDIENTS'] === 'true'
const evidence = path.resolve('docs/engineering/evidence/BRASEA-ENG-015')
const run = Date.now().toString(36).toUpperCase()
const ORGANIZATION = 'Casa Aurora Editada'

test.skip(!live, 'Ensaio ao vivo desligado.')
test.describe.configure({ mode: 'serial' })

const shots: string[] = []
async function shot(page: Page, name: string, fullPage = true) {
  shots.push(name)
  await capture(page, path.join(evidence, `${name}.png`), { fullPage })
}

async function axe(page: Page, label: string) {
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

type Item = { id: string; organizationId: string; version: number; name: string }

test('ciclo real de ingrediente do OWNER, papéis, isolamento e falhas', async ({ browser }) => {
  mkdirSync(evidence, { recursive: true })
  const categoryName = `E2E Laticínios ${run}`
  const ingredientName = `E2E Leite integral ${run}`
  const code = `E2E-${run}`
  const apiName = `E2E Farinha ${run}`
  const apiCode = `E2F-${run}`

  // 1. OWNER autentica no Keycloak e chega a ingredientes pela navegação do Management.
  const owner = await openRole(browser, 'brasea.dev', required('BRASEA_DEV_USER_PASSWORD'))
  const page = owner.page
  await chooseOrganization(page)
  await page
    .getByRole('navigation', { name: 'Navegação principal' })
    .getByRole('link', { name: 'Ingredientes' })
    .click()
  await expect(page).toHaveURL(/\/app\/management\/ingredients$/)
  await expect(page.getByRole('heading', { level: 1, name: 'Ingredientes' })).toBeVisible()
  await shot(page, 'ingredientes-inicial-light')

  // 2. Command Palette oferece as seções autorizadas.
  await page.keyboard.press('Control+k')
  const palette = page.getByRole('combobox', { name: 'Buscar destino' })
  await expect(palette).toBeVisible()
  await palette.fill('ingred')
  await expect(page.getByRole('option', { name: /Categorias de ingrediente/ })).toBeVisible()
  await shot(page, 'command-palette-ingredientes', false)
  await page.keyboard.press('Escape')

  // 3. Categoria de ingrediente persistida.
  await page.getByRole('link', { name: 'Categorias de ingrediente', exact: true }).first().click()
  await expect(
    page.getByRole('heading', { level: 1, name: 'Categorias de ingrediente' }),
  ).toBeVisible()
  await page.getByRole('button', { name: 'Nova categoria' }).first().click()
  const categoryDialog = page.getByRole('dialog', { name: 'Nova categoria de ingrediente' })
  await categoryDialog.getByLabel(/^Nome/).fill(categoryName)
  await categoryDialog.getByLabel(/^Descrição/).fill('Categoria sintética do ensaio ENG-015.')
  await shot(page, 'modal-categoria-ingrediente', false)
  await axe(page, 'modal categoria de ingrediente')
  await categoryDialog.getByRole('button', { name: 'Criar categoria' }).click()
  await expect(page.getByText('Categoria criada')).toBeVisible()
  await page.reload()
  await expect(page.getByRole('heading', { name: categoryName })).toBeVisible()
  await shot(page, 'categorias-ingrediente-light')
  await axe(page, 'categorias de ingrediente claro')

  // 4. Ingrediente pela interface: a dimensão restringe a unidade base.
  await page.getByRole('link', { name: 'Ingredientes', exact: true }).last().click()
  await expect(page.getByRole('heading', { level: 1, name: 'Ingredientes' })).toBeVisible()
  await page.getByRole('button', { name: 'Novo ingrediente' }).first().click()
  const dialog = page.getByRole('dialog', { name: 'Novo ingrediente' })
  await dialog.getByLabel(/^Nome/).fill(ingredientName)
  await dialog.getByLabel(/^Código/).fill(code.toLowerCase())
  await dialog.getByLabel(/^Categoria/).selectOption({ label: categoryName })
  const unit = dialog.getByLabel(/^Unidade base/)
  await expect(unit.locator('option')).toHaveText([
    'miligrama (mg)',
    'grama (g)',
    'quilograma (kg)',
  ])
  await dialog.getByLabel(/^Dimensão de medida/).selectOption('VOLUME')
  await expect(unit).toHaveValue('ML')
  await expect(unit.locator('option')).toHaveText(['mililitro (mL)', 'litro (L)'])
  await unit.selectOption('L')
  await shot(page, 'modal-novo-ingrediente', false)
  await axe(page, 'modal ingrediente')
  await dialog.getByRole('button', { name: 'Criar ingrediente' }).click()
  await expect(page.getByText('Ingrediente criado')).toBeVisible()
  const row = page.getByRole('row', { name: new RegExp(ingredientName) })
  await expect(row).toBeVisible()
  await expect(row).toContainText(code)

  const organizationId = await page.evaluate(() =>
    window.localStorage.getItem('brasea.organization'),
  )
  expect(organizationId).toBeTruthy()
  const org = organizationId!
  const created = await apiJson(page, org, `ingredients?search=${code}&status=ALL`)
  const ingredient = (created.items as Array<Item & { code: string; baseUnit: string }>).find(
    (item) => item.code === code,
  )!
  expect(ingredient.baseUnit).toBe('L')
  const single = await page.request.get(
    `/api/v1/operations/organizations/${org}/ingredients/${ingredient.id}`,
  )
  expect(single.status()).toBe(200)
  expect(single.headers()['etag']).toBe('"0"')
  const categories = await apiJson(
    page,
    org,
    `ingredient-categories?status=ALL&search=${encodeURIComponent(categoryName)}`,
  )
  const category = (categories.items as Item[])[0]!

  // 5. Segundo ingrediente pela API, com idempotência real.
  const body = {
    name: apiName,
    code: apiCode,
    categoryId: category.id,
    measurementDimension: 'MASS',
    baseUnit: 'KG',
  }
  const key = `e2e-ingredient-${run}-000000`
  const first = await mutate(page, 'POST', 'ingredients', org, {
    headers: { 'Idempotency-Key': key },
    data: body,
  })
  expect(first.status()).toBe(201)
  const replay = await mutate(page, 'POST', 'ingredients', org, {
    headers: { 'Idempotency-Key': key },
    data: body,
  })
  expect(replay.status()).toBe(201)
  expect(replay.headers()['idempotent-replayed']).toBe('true')
  expect(((await replay.json()) as Item).id).toBe(((await first.json()) as Item).id)
  const reused = await mutate(page, 'POST', 'ingredients', org, {
    headers: { 'Idempotency-Key': key },
    data: { ...body, name: `${apiName} outro` },
  })
  expect(reused.status()).toBe(409)
  expect(((await reused.json()) as { code: string }).code).toBe('IDEMPOTENCY_CONFLICT')

  // 6. Dimensão incompatível e dimensão imutável, recusadas pelo servidor.
  const incompatible = await mutate(page, 'POST', 'ingredients', org, {
    headers: { 'Idempotency-Key': `e2e-incompatible-${run}-0000` },
    data: { name: `E2E Inválido ${run}`, measurementDimension: 'MASS', baseUnit: 'L' },
  })
  expect(incompatible.status()).toBe(400)
  expect(((await incompatible.json()) as { code: string }).code).toBe('INCOMPATIBLE_UNIT')
  const immutable = await mutate(page, 'PATCH', `ingredients/${ingredient.id}`, org, {
    headers: { 'If-Match': '"0"' },
    data: { baseUnit: 'G' },
  })
  expect(immutable.status()).toBe(409)
  expect(((await immutable.json()) as { code: string }).code).toBe(
    'MEASUREMENT_DIMENSION_IMMUTABLE',
  )
  const noIfMatch = await mutate(page, 'PATCH', `ingredients/${ingredient.id}`, org, {
    data: { name: 'Sem If-Match' },
  })
  expect(noIfMatch.status()).toBe(428)

  // 7. Indicadores reais conferidos com a API.
  await page.reload()
  const summary = await apiJson(page, org, 'ingredients/summary')
  const indicators = page.getByRole('region', { name: 'Indicadores de ingredientes' })
  await expect(indicators).toContainText(String(summary['totalIngredients']))
  await expect(indicators).toContainText(String(summary['activeIngredients']))
  await expect(indicators).toContainText(String(summary['activeCategories']))
  await shot(page, 'indicadores-reais')

  // 8. Busca, filtros, ordenação e visualizações.
  const search = page.getByLabel('Buscar por nome ou código')
  await search.fill(code)
  await expect(page.getByRole('row')).toHaveCount(2)
  await shot(page, 'pesquisa-codigo')
  await search.fill(run)
  await expect(page.getByRole('row')).toHaveCount(3)
  await page.getByLabel('Dimensão', { exact: true }).selectOption('VOLUME')
  await expect(page.getByRole('row')).toHaveCount(2)
  await page.getByLabel('Unidade base', { exact: true }).selectOption('L')
  await expect(page.getByRole('row', { name: new RegExp(ingredientName) })).toBeVisible()
  await shot(page, 'filtro-dimensao-unidade')
  await page.getByLabel('Dimensão', { exact: true }).selectOption('')
  await page.getByLabel('Unidade base', { exact: true }).selectOption('')
  await page.getByLabel('Categoria', { exact: true }).selectOption({ label: categoryName })
  await page.getByLabel('Ordenar por', { exact: true }).selectOption('name,desc')
  await expect(page.getByRole('row').nth(1)).toContainText(ingredientName)
  await page.getByLabel('Ordenar por', { exact: true }).selectOption('name,asc')
  await expect(page.getByRole('row').nth(1)).toContainText(apiName)
  await shot(page, 'filtro-categoria-ordenacao')
  await axe(page, 'ingredientes filtros')
  await page.getByRole('button', { name: 'Cards' }).click()
  await expect(page.getByRole('list', { name: 'Ingredientes em cards' })).toContainText(
    ingredientName,
  )
  await shot(page, 'ingredientes-cards-light')
  await axe(page, 'cards claro')
  await page.getByRole('button', { name: 'Tabela' }).click()
  await shot(page, 'ingredientes-tabela-light')

  // 9. Edição dentro da dimensão, com If-Match; conflito com versão antiga.
  await page.getByRole('button', { name: `Editar ${ingredientName}` }).click()
  const edit = page.getByRole('dialog', { name: 'Editar ingrediente' })
  await expect(edit.getByLabel(/^Dimensão de medida/)).toHaveValue('Volume')
  await expect(edit.getByLabel(/^Dimensão de medida/)).not.toBeEditable()
  await edit.getByLabel(/^Unidade base/).selectOption('ML')
  await shot(page, 'modal-edicao-ingrediente', false)
  await edit.getByRole('button', { name: 'Salvar alterações' }).click()
  await expect(page.getByText('Ingrediente atualizado')).toBeVisible()
  await expect(page.getByRole('row', { name: new RegExp(ingredientName) })).toContainText('mL')
  const stale = await mutate(page, 'PATCH', `ingredients/${ingredient.id}`, org, {
    headers: { 'If-Match': '"0"' },
    data: { name: 'Sobrescrita indevida' },
  })
  expect(stale.status()).toBe(412)

  // 10. Arquivar com confirmação, consultar arquivados, reativar.
  await page.getByRole('button', { name: `Arquivar ${ingredientName}` }).click()
  const confirm = page.getByRole('dialog', { name: 'Arquivar ingrediente' })
  await shot(page, 'arquivamento-confirmacao', false)
  await axe(page, 'confirmação')
  await confirm.getByRole('button', { name: 'Arquivar' }).click()
  await expect(page.getByText('Ingrediente arquivado')).toBeVisible()
  await page.getByLabel('Status', { exact: true }).selectOption('ARCHIVED')
  await expect(page.getByRole('row', { name: new RegExp(ingredientName) })).toContainText(
    'Arquivado',
  )
  await shot(page, 'ingredientes-arquivados')
  await page.getByRole('button', { name: `Reativar ${ingredientName}` }).click()
  await page
    .getByRole('dialog', { name: 'Reativar ingrediente' })
    .getByRole('button', { name: 'Reativar' })
    .click()
  await expect(page.getByText('Ingrediente reativado')).toBeVisible()
  await page.getByLabel('Status', { exact: true }).selectOption('ACTIVE')

  // 11. Categoria em uso: a interface explica e o servidor recusa (409).
  const inUse = await mutate(page, 'POST', `ingredient-categories/${category.id}/archive`, org, {
    headers: { 'If-Match': `"${category.version}"` },
  })
  expect(inUse.status()).toBe(409)
  expect(((await inUse.json()) as { code: string }).code).toBe('INGREDIENT_CATEGORY_IN_USE')
  await page.getByRole('link', { name: 'Categorias de ingrediente', exact: true }).first().click()
  await page.getByRole('button', { name: `Arquivar ${categoryName}` }).click()
  const explain = page.getByRole('dialog', { name: 'Arquivar categoria' })
  await expect(explain).toContainText('não será arquivada agora')
  await shot(page, 'categoria-em-uso', false)
  await explain.getByRole('button', { name: 'Entendi' }).click()

  // 12. Tema escuro, axe e viewports.
  await page.getByRole('button', { name: 'Ativar tema escuro' }).click()
  await shot(page, 'categorias-ingrediente-dark')
  await axe(page, 'categorias de ingrediente escuro')
  await page.getByRole('link', { name: 'Ingredientes', exact: true }).last().click()
  await expect(page.getByRole('row', { name: new RegExp(ingredientName) })).toBeVisible()
  await shot(page, 'ingredientes-tabela-dark')
  await axe(page, 'ingredientes escuro')
  await page.getByRole('button', { name: 'Cards' }).click()
  await shot(page, 'ingredientes-cards-dark')
  await axe(page, 'cards escuro')
  await page.getByRole('button', { name: 'Novo ingrediente' }).first().click()
  await shot(page, 'modal-novo-ingrediente-dark', false)
  await axe(page, 'modal ingrediente escuro')
  await page.keyboard.press('Escape')
  await page.getByRole('button', { name: 'Ativar tema claro' }).click()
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
    await expect(page.getByRole('heading', { level: 1, name: 'Ingredientes' })).toBeVisible()
    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth > document.documentElement.clientWidth + 1,
    )
    expect(overflow, viewport.name).toBe(false)
    await shot(page, `ingredientes-${viewport.name}`)
  }
  await page.setViewportSize({ width: 1440, height: 900 })

  // 13. Teclado: o modal prende o foco e devolve ao botão; estado vazio real.
  const newButton = page.getByRole('button', { name: 'Novo ingrediente' }).first()
  await newButton.focus()
  await page.keyboard.press('Enter')
  await expect(page.getByRole('dialog', { name: 'Novo ingrediente' })).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(newButton).toBeFocused()
  await page.getByLabel('Buscar por nome ou código').fill(`sem-resultado-${run}`)
  await expect(page.getByText('Nenhum ingrediente corresponde aos filtros')).toBeVisible()
  await shot(page, 'estado-vazio')
  await page.getByLabel('Buscar por nome ou código').fill('')

  // 14. MANAGER: leitura com unidade, sem ações; escrita direta recusada.
  const manager = await openRole(browser, 'brasea.gestor', required('BRASEA_MANAGER_USER_PASSWORD'))
  await manager.page.goto('/app/management/ingredients')
  await manager.page.getByLabel('Buscar por nome ou código').fill(code)
  await expect(manager.page.getByRole('row', { name: new RegExp(ingredientName) })).toBeVisible()
  await expect(manager.page.getByRole('button', { name: 'Novo ingrediente' })).toHaveCount(0)
  await expect(manager.page.getByRole('button', { name: `Editar ${ingredientName}` })).toHaveCount(
    0,
  )
  await shot(manager.page, 'manager-somente-leitura')
  await axe(manager.page, 'manager')
  const unitId = await assignedUnit(manager.page, org)
  const managerWrite = await mutate(manager.page, 'POST', `ingredients?unitId=${unitId}`, org, {
    headers: { 'Idempotency-Key': `e2e-manager-${run}-000000` },
    data: { name: 'Tentativa', measurementDimension: 'COUNT', baseUnit: 'UNIT' },
  })
  expect(managerWrite.status()).toBe(403)
  const managerPatch = await mutate(
    manager.page,
    'PATCH',
    `ingredients/${ingredient.id}?unitId=${unitId}`,
    org,
    { headers: { 'If-Match': '"3"' }, data: { name: 'Alterado pelo gestor' } },
  )
  expect(managerPatch.status()).toBe(403)

  // 15. CASHIER e KITCHEN: sem ingredientes na interface e na API.
  for (const [username, secret] of [
    ['brasea.caixa', 'BRASEA_CASHIER_USER_PASSWORD'],
    ['brasea.kitchen', 'BRASEA_KITCHEN_USER_PASSWORD'],
  ] as const) {
    const role = await openRole(browser, username, required(secret))
    await expect(
      role.page
        .getByRole('navigation', { name: 'Navegação principal' })
        .getByRole('link', { name: 'Ingredientes' }),
    ).toHaveCount(0)
    await role.page.goto('/app/management/ingredients')
    await expect(role.page.getByText('Acesso indisponível')).toBeVisible()
    await expect(role.page.getByRole('table')).toHaveCount(0)
    const roleUnit = await assignedUnit(role.page, org)
    const denied = await role.page.request.get(
      `/api/v1/operations/organizations/${org}/ingredients?unitId=${roleUnit}`,
    )
    expect(denied.status(), username).toBe(403)
    await shot(role.page, `${username.replace('brasea.', '')}-sem-ingredientes`)
    await role.context.close()
  }

  // 16. Revogação com sessão ativa: suspende o gestor, a próxima chamada falha; reativa.
  const members = await page.request.get(`/api/v1/identity/organizations/${org}/members`)
  const gestor = (
    (await members.json()) as Array<{
      id: string
      role: string
      version: number
      unitIds: string[]
    }>
  ).find((member) => member.role === 'MANAGER')!
  const suspend = await mutate(page, 'PATCH', '', org, {
    url: `/api/v1/identity/organizations/${org}/members/${gestor.id}`,
    headers: { 'If-Match': `"${gestor.version}"` },
    data: { role: 'MANAGER', status: 'SUSPENDED', unitIds: gestor.unitIds },
  })
  expect(suspend.status()).toBe(200)
  const revoked = await manager.page.request.get(
    `/api/v1/operations/organizations/${org}/ingredients?unitId=${unitId}`,
  )
  expect(revoked.status()).toBe(403)
  await manager.page.reload()
  await expect(
    manager.page.getByText(/Acesso indisponível|Acesso aos ingredientes indisponível/).first(),
  ).toBeVisible()
  await expect(manager.page.getByRole('table')).toHaveCount(0)
  await shot(manager.page, 'manager-revogado')
  const suspended = (await suspend.json()) as { version: number }
  const restore = await mutate(page, 'PATCH', '', org, {
    url: `/api/v1/identity/organizations/${org}/members/${gestor.id}`,
    headers: { 'If-Match': `"${suspended.version}"` },
    data: { role: 'MANAGER', status: 'ACTIVE', unitIds: gestor.unitIds },
  })
  expect(restore.status()).toBe(200)
  const restored = await manager.page.request.get(
    `/api/v1/operations/organizations/${org}/ingredients?unitId=${unitId}`,
  )
  expect(restored.status()).toBe(200)
  await manager.context.close()

  // 17. Segunda organização (Casa Isolada): nada da organização A atravessa.
  const isolated = await openRole(
    browser,
    'brasea.isolada',
    required('BRASEA_ISOLATION_USER_PASSWORD'),
  )
  await isolated.page.goto('/app/workspace')
  const isolatedOrg = await isolated.page.evaluate(() =>
    window.localStorage.getItem('brasea.organization'),
  )
  expect(isolatedOrg).toBeTruthy()
  expect(isolatedOrg).not.toBe(org)
  const crossList = await isolated.page.request.get(
    `/api/v1/operations/organizations/${org}/ingredients`,
  )
  expect(crossList.status()).toBe(403)
  const crossItem = await isolated.page.request.get(
    `/api/v1/operations/organizations/${isolatedOrg}/ingredients/${ingredient.id}`,
  )
  expect(crossItem.status()).toBe(404)
  const ownList = await isolated.page.request.get(
    `/api/v1/operations/organizations/${isolatedOrg}/ingredients?status=ALL&search=${code}`,
  )
  expect(ownList.status()).toBe(200)
  expect(((await ownList.json()) as { totalElements: number }).totalElements).toBe(0)
  const stolen = await mutate(isolated.page, 'POST', 'ingredients', isolatedOrg!, {
    headers: { 'Idempotency-Key': `e2e-isolated-${run}-0000000` },
    data: {
      name: 'Invasão',
      categoryId: category.id,
      measurementDimension: 'COUNT',
      baseUnit: 'UNIT',
    },
  })
  expect(stolen.status()).toBe(404)
  expect(((await stolen.json()) as { code: string }).code).toBe('INGREDIENT_CATEGORY_NOT_FOUND')
  const crossPatch = await mutate(
    isolated.page,
    'PATCH',
    `ingredients/${ingredient.id}`,
    isolatedOrg!,
    { headers: { 'If-Match': '"3"' }, data: { name: 'Invadido' } },
  )
  expect(crossPatch.status()).toBe(404)
  const noCsrf = await isolated.page.request.post(
    `/api/v1/operations/organizations/${isolatedOrg}/ingredients`,
    { data: { name: 'Sem CSRF' } },
  )
  expect(noCsrf.status()).toBe(403)
  await isolated.context.close()

  // 18. Versão final: criação + edição + arquivar + reativar = 4 mudanças (auditoria no banco).
  const after = await page.request.get(
    `/api/v1/operations/organizations/${org}/ingredients/${ingredient.id}`,
  )
  expect(after.status()).toBe(200)
  expect(after.headers()['etag']).toBe('"3"')

  // 19. Identity indisponível: fail-closed real, nada é exibido; o retorno é verificado fora.
  if (process.env['BRASEA_LIVE_IDENTITY_RESTART'] === 'true') {
    stopIdentity()
    const down = await page.request.get(`/api/v1/operations/organizations/${org}/ingredients`)
    expect(down.status()).toBe(503)
    expect(((await down.json()) as { code: string }).code).toBe('IDENTITY_UNAVAILABLE')
    await page.reload()
    await expect(
      page
        .getByText(/Contexto indisponível|Ingredientes indisponíveis|Não foi possível consultar/)
        .first(),
    ).toBeVisible()
    await expect(page.getByRole('table')).toHaveCount(0)
    await shot(page, 'identity-indisponivel')
  }
  await owner.context.close()
  console.log(
    `ENG-015 evidências: ${shots.length} capturas; ingrediente ${ingredient.id}; organização ${org}; ensaio ${run}`,
  )
})

async function assignedUnit(page: Page, organizationId: string) {
  const context = await page.request.get(`/api/v1/identity/organizations/${organizationId}/context`)
  expect(context.status()).toBe(200)
  return ((await context.json()) as { unitIds: string[] }).unitIds[0] ?? ''
}

async function apiJson(page: Page, organizationId: string, suffix: string) {
  const response = await page.request.get(
    `/api/v1/operations/organizations/${organizationId}/${suffix}`,
  )
  expect(response.status(), suffix).toBe(200)
  return (await response.json()) as Record<string, unknown>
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
  await page.getByRole('link', { name: 'Acessar com segurança' }).click()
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
