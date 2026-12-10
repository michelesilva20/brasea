import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { ThemeProvider } from '@brasea/ui'
import { routes } from '../../../app/router/routes.tsx'
import type { CostEntry, IngredientCost, RecipeCost, RecipeCostLine } from './costs-api.ts'

const organization = {
  id: '11111111-1111-4111-8111-111111111111',
  displayName: 'Casa Ana',
  businessType: 'CAFE',
  status: 'ACTIVE',
  countryCode: 'BR',
  defaultCurrency: 'BRL',
  version: 0,
}
const unit = {
  id: '22222222-2222-4222-8222-222222222222',
  organizationId: organization.id,
  displayName: 'Unidade Centro',
  city: 'Campinas',
  timeZone: 'America/Sao_Paulo',
  status: 'ACTIVE',
  version: 0,
}
const profile = {
  id: '50a127bb-2477-4d43-a6a1-d6e9e5fbc634',
  displayName: 'Ana Costa',
  email: 'ana@localhost',
  emailVerified: true,
  status: 'ACTIVE',
  createdAt: '2026-11-30T12:00:00Z',
  updatedAt: '2026-11-30T12:00:00Z',
  version: 0,
}

const OWNER = [
  'organization.update',
  'management.access',
  'recipes.read',
  'recipes.manage',
  'costs.read',
  'costs.manage',
]
const MANAGER = ['management.access', 'recipes.read', 'costs.read']
const KITCHEN = ['unit.read', 'context.read', 'kitchen.access', 'recipes.read']

const RECIPE_ID = '33333333-3333-4333-8333-333333333333'
const FLOUR = '44444444-4444-4444-8444-444444444444'
const EGG = '55555555-5555-4555-8555-555555555555'

const entry = (number: number, amount: string): CostEntry => ({
  ingredientId: FLOUR,
  number,
  amount,
  currency: 'BRL',
  quantity: '5',
  unit: 'KG',
  recordedAt: '2026-12-10T10:00:00Z',
  recordedByProfileId: profile.id,
})
const flour: IngredientCost = {
  ingredientId: FLOUR,
  ingredientName: 'Farinha de trigo',
  ingredientCode: 'FAR-1',
  ingredientStatus: 'ACTIVE',
  measurementDimension: 'MASS',
  baseUnit: 'KG',
  currentCost: entry(1, '28.90'),
  costPerBaseUnit: '5.780000',
}
const egg: IngredientCost = {
  ingredientId: EGG,
  ingredientName: 'Ovo',
  ingredientCode: null,
  ingredientStatus: 'ACTIVE',
  measurementDimension: 'COUNT',
  baseUnit: 'UNIT',
  currentCost: null,
  costPerBaseUnit: null,
}
const complete: RecipeCostLine = {
  recipeId: RECIPE_ID,
  recipeName: 'Pão da casa',
  recipeStatus: 'ACTIVE',
  versionNumber: 2,
  productId: '66666666-6666-4666-8666-666666666666',
  productName: 'Pão',
  currency: 'BRL',
  yield: { quantity: '4', unit: 'PORTION' },
  coverage: 'COMPLETE',
  total: '7.33',
  missingItems: 0,
  costPerYieldUnit: '1.833333',
  priceComparison: { price: '12.00', costPercent: '15.28', grossMargin: '10.17' },
}
const incomplete: RecipeCostLine = {
  ...complete,
  recipeId: '77777777-7777-4777-8777-777777777777',
  recipeName: 'Bolo',
  coverage: 'INCOMPLETE',
  total: null,
  missingItems: 1,
  costPerYieldUnit: null,
  priceComparison: null,
}
const recipeDetail = {
  id: RECIPE_ID,
  organizationId: organization.id,
  name: 'Pão da casa',
  description: null,
  productId: null,
  productName: null,
  productStatus: null,
  status: 'ACTIVE',
  currentVersion: 2,
  publishedAt: '2026-12-08T10:00:00Z',
  hasUnpublishedChanges: false,
  createdAt: '2026-12-08T09:00:00Z',
  updatedAt: '2026-12-08T10:00:00Z',
  version: 3,
  draft: { yield: { quantity: '4', unit: 'PORTION' }, items: [], steps: [], notes: null },
}

type Handler = (url: URL, init: RequestInit) => Response | undefined
let calls: Array<{ url: URL; init: RequestInit }> = []

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': status >= 400 ? 'application/problem+json' : 'application/json' },
  })
}

function page<T>(items: T[]) {
  return json({ items, page: 0, size: 12, totalElements: items.length, totalPages: 1 })
}

function roleOf(permissions: string[]) {
  if (permissions.includes('organization.update')) return 'OWNER'
  if (permissions.includes('management.access')) return 'MANAGER'
  if (permissions.includes('kitchen.access')) return 'KITCHEN'
  return 'CASHIER'
}

function mockApi(permissions: string[], operations: Handler) {
  calls = []
  const owner = permissions.includes('organization.update')
  vi.stubGlobal(
    'fetch',
    vi.fn((input: RequestInfo | URL, init: RequestInit = {}) => {
      const url = new URL(String(input), 'http://localhost')
      calls.push({ url, init })
      const path = url.pathname
      if (path.endsWith('/api/v1/auth/session')) {
        return Promise.resolve(json({ authenticated: true, subject: 'ana', displayName: 'Ana' }))
      }
      if (path.endsWith('/profiles/me')) return Promise.resolve(json(profile))
      if (path.startsWith('/api/v1/operations/')) {
        return Promise.resolve(operations(url, init) ?? json({ code: 'X' }, 404))
      }
      if (path.endsWith('/organizations')) return Promise.resolve(json([organization]))
      if (path.endsWith('/context')) {
        return Promise.resolve(
          json({
            profileId: profile.id,
            organizationId: organization.id,
            unitId: owner ? null : unit.id,
            role: roleOf(permissions),
            scope: owner ? 'ORGANIZATION' : 'UNIT',
            catalogVersion: '2026.12.10',
            permissions,
            unitIds: [unit.id],
          }),
        )
      }
      if (path.endsWith('/units')) return Promise.resolve(json([unit]))
      return Promise.resolve(json({}, 404))
    }),
  )
}

let ingredients: IngredientCost[] = []
let recordStatus = 201

const standard: Handler = (url, init) => {
  const path = url.pathname
  if (path.endsWith('/ingredient-costs/summary')) {
    return json({
      activeIngredients: 2,
      withCost: 1,
      withoutCost: 1,
      publishedRecipes: 2,
      completeRecipes: 1,
      incompleteRecipes: 1,
    })
  }
  if (path.endsWith('/ingredient-costs')) return page(ingredients)
  if (path.endsWith('/entries') && init.method === 'POST') {
    if (recordStatus !== 201) {
      return json({ code: 'INGREDIENT_ARCHIVED', detail: '' }, recordStatus)
    }
    const body = JSON.parse(String(init.body)) as { amount: string }
    ingredients = [{ ...flour, currentCost: entry(2, body.amount) }, egg]
    return json(entry(2, body.amount), 201)
  }
  if (path.endsWith('/entries')) return page([entry(2, '30.00'), entry(1, '28.90')])
  if (path.endsWith('/recipe-costs')) return page([incomplete, complete])
  if (path.endsWith(`/recipe-costs/${RECIPE_ID}`)) {
    const draft = url.searchParams.get('content') === 'DRAFT'
    const detail: RecipeCost = {
      ...(draft ? { ...incomplete, recipeId: RECIPE_ID, versionNumber: null } : complete),
      items: [
        {
          ingredientId: FLOUR,
          ingredientName: 'Farinha de trigo',
          ingredientStatus: 'ACTIVE',
          quantity: '1',
          unit: 'KG',
          reference: entry(1, '28.90'),
          cost: '5.780000',
        },
        ...(draft
          ? [
              {
                ingredientId: EGG,
                ingredientName: 'Ovo',
                ingredientStatus: 'ACTIVE' as const,
                quantity: '6',
                unit: 'UNIT' as const,
                reference: null,
                cost: null,
              },
            ]
          : []),
      ],
    }
    return json(detail)
  }
  if (path.endsWith(`/recipes/${RECIPE_ID}`)) return json(recipeDetail)
  if (path.endsWith(`/recipes/${RECIPE_ID}/versions`)) return page([])
  if (path.endsWith('/ingredients')) return page([])
  return undefined
}

function renderAt(path: string) {
  return render(
    <ThemeProvider defaultMode="light">
      <RouterProvider router={createMemoryRouter(routes, { initialEntries: [path] })} />
    </ThemeProvider>,
  )
}

function costCalls() {
  return calls.filter((call) => /-costs/.test(call.url.pathname))
}

describe('Management · Custos', () => {
  beforeEach(() => {
    ingredients = [flour, egg]
    recordStatus = 201
  })
  afterEach(() => {
    vi.unstubAllGlobals()
    window.localStorage.clear()
  })

  it('proprietário vê indicadores e registra um custo em decimal textual', async () => {
    const user = userEvent.setup()
    mockApi(OWNER, standard)
    renderAt('/app/management/costs')
    const table = await screen.findByRole('table')
    const row = within(table).getByRole('row', { name: /Farinha de trigo/ })
    expect(row).toHaveTextContent(/R\$\s28,90 por 5 kg/)
    expect(row).toHaveTextContent(/R\$\s5,78 \/ kg/)
    expect(within(table).getByRole('row', { name: /Ovo/ })).toHaveTextContent('Sem custo')
    expect(screen.queryByRole('button', { name: 'Histórico de custo de Ovo' })).toBeNull()

    await user.click(screen.getByRole('button', { name: 'Registrar custo de Farinha de trigo' }))
    const dialog = await screen.findByRole('dialog')
    await user.type(within(dialog).getByLabelText(/Valor pago/), '1.030,5')
    const quantity = within(dialog).getByLabelText(/Quantidade comprada/)
    await user.clear(quantity)
    await user.type(quantity, '2,5')
    await user.click(within(dialog).getByRole('button', { name: 'Registrar' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    const post = costCalls().find((call) => call.init.method === 'POST')!
    expect(post.url.pathname).toContain(`/ingredient-costs/${FLOUR}/entries`)
    expect(JSON.parse(String(post.init.body))).toEqual({
      amount: '1030.50',
      currency: 'BRL',
      quantity: '2.5',
      unit: 'KG',
    })
    const headers = post.init.headers as Record<string, string>
    expect(headers['Idempotency-Key']).toMatch(/^brasea-/)
    expect(headers['X-XSRF-TOKEN']).toBeDefined()
    expect(await screen.findByText(/R\$\s1\.030,50 por/)).toBeVisible()
  }, 20000)

  it('valida antes de enviar e mostra a recusa do servidor sem fechar', async () => {
    const user = userEvent.setup()
    recordStatus = 409
    mockApi(OWNER, standard)
    renderAt('/app/management/costs')
    await user.click(await screen.findByRole('button', { name: 'Registrar custo de Ovo' }))
    const dialog = await screen.findByRole('dialog')
    await user.click(within(dialog).getByRole('button', { name: 'Registrar' }))
    expect(await within(dialog).findByText('Informe o valor pago.')).toBeVisible()
    const quantity = within(dialog).getByLabelText(/Quantidade comprada/)
    await user.clear(quantity)
    await user.type(quantity, '1,5')
    expect(await within(dialog).findByText(/só números inteiros/)).toBeVisible()
    expect(costCalls().some((call) => call.init.method === 'POST')).toBe(false)
    await user.clear(quantity)
    await user.type(quantity, '30')
    await user.type(within(dialog).getByLabelText(/Valor pago/), '0')
    await user.click(within(dialog).getByRole('button', { name: 'Registrar' }))
    expect(await within(dialog).findByText(/está arquivado e não recebe custo novo/)).toBeVisible()
  })

  it('mostra o histórico com o registro atual marcado', async () => {
    const user = userEvent.setup()
    mockApi(OWNER, standard)
    renderAt('/app/management/costs')
    await user.click(
      await screen.findByRole('button', { name: 'Histórico de custo de Farinha de trigo' }),
    )
    const items = within(
      await screen.findByRole('list', { name: 'Custos registrados' }),
    ).getAllByRole('listitem')
    expect(items).toHaveLength(2)
    expect(items[0]).toHaveTextContent('Atual')
    expect(items[1]).not.toHaveTextContent('Atual')
  })

  it('gerente consulta sem poder registrar', async () => {
    mockApi(MANAGER, standard)
    renderAt('/app/management/costs')
    expect(await screen.findByRole('table')).toBeVisible()
    expect(screen.getByText(/Consulta somente leitura/)).toBeVisible()
    expect(screen.queryByRole('button', { name: /Registrar custo/ })).toBeNull()
    expect(costCalls().every((call) => call.url.searchParams.get('unitId') === unit.id)).toBe(true)
  })

  it('receita incompleta não mostra valor; a completa mostra porção, percentual e margem', async () => {
    mockApi(OWNER, standard)
    renderAt('/app/management/costs/recipes')
    const table = await screen.findByRole('table')
    const missing = within(table).getByRole('row', { name: /Bolo/ })
    expect(missing).toHaveTextContent('Incompleto · 1 sem custo')
    expect(missing).not.toHaveTextContent('R$')
    const full = within(table).getByRole('row', { name: /Pão da casa/ })
    expect(full).toHaveTextContent(/R\$\s7,33/)
    expect(full).toHaveTextContent(/R\$\s1,833333/)
    expect(full).toHaveTextContent('15,28%')
    expect(full).toHaveTextContent(/R\$\s10,17/)
  })

  it('painel da ficha alterna entre a versão publicada e o rascunho salvo', async () => {
    const user = userEvent.setup()
    mockApi(MANAGER, standard)
    renderAt(`/app/management/recipes/${RECIPE_ID}`)
    expect(await screen.findByText('Custo total')).toBeVisible()
    expect(screen.getByText('15,28%')).toBeVisible()
    await user.click(screen.getByText('Rascunho salvo'))
    expect(await screen.findByText(/O total aparece quando todos/)).toBeVisible()
    expect(screen.queryByText('Custo total')).toBeNull()
    expect(screen.getByText('Sem custo')).toBeVisible()
  })

  it('cozinha lê a ficha sem painel, sem link e sem nenhuma consulta de custo', async () => {
    mockApi(KITCHEN, standard)
    renderAt(`/app/management/recipes/${RECIPE_ID}`)
    expect(await screen.findByRole('heading', { level: 1, name: 'Pão da casa' })).toBeVisible()
    expect(screen.queryByRole('link', { name: 'Custos' })).toBeNull()
    expect(screen.queryByText('Custo total')).toBeNull()
    expect(costCalls()).toHaveLength(0)
  })

  it('cozinha não abre a tela de custos', async () => {
    mockApi(KITCHEN, standard)
    renderAt('/app/management/costs')
    expect(await screen.findByRole('heading', { name: 'Acesso indisponível' })).toBeVisible()
    expect(costCalls()).toHaveLength(0)
  })
})
