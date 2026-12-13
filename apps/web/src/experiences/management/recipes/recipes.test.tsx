import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { ThemeProvider } from '@brasea/ui'
import { routes } from '../../../app/router/routes.tsx'
import type { Recipe, RecipeListItem } from './recipes-api.ts'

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
  'catalog.read',
  'ingredients.read',
  'recipes.read',
  'recipes.manage',
]
const MANAGER = ['management.access', 'catalog.read', 'ingredients.read', 'recipes.read']
const KITCHEN = ['unit.read', 'context.read', 'kitchen.access', 'recipes.read']
const CASHIER = ['unit.read', 'context.read', 'pos.access']

const RECIPE_ID = '33333333-3333-4333-8333-333333333333'
const FLOUR = '44444444-4444-4444-8444-444444444444'
const EGG = '55555555-5555-4555-8555-555555555555'

const header = {
  id: RECIPE_ID,
  organizationId: organization.id,
  name: 'Pão de fermentação natural',
  description: 'Massa base da casa',
  productId: null,
  productName: null,
  productStatus: null,
  status: 'ACTIVE' as const,
  currentVersion: 1,
  publishedAt: '2026-12-08T10:00:00Z',
  hasUnpublishedChanges: false,
  createdAt: '2026-12-08T09:00:00Z',
  updatedAt: '2026-12-08T10:00:00Z',
  version: 3,
}
const listItem: RecipeListItem = { ...header, draftItemCount: 1 }
const recipe: Recipe = {
  ...header,
  draft: {
    yield: { quantity: '8', unit: 'PORTION' },
    items: [
      {
        ingredientId: FLOUR,
        ingredientName: 'Farinha de trigo',
        ingredientStatus: 'ACTIVE',
        measurementDimension: 'MASS',
        quantity: '1.5',
        unit: 'KG',
        canonicalQuantity: '1500',
        canonicalUnit: 'G',
      },
    ],
    steps: ['Misturar', 'Assar'],
    notes: null,
  },
}
const ingredient = (
  id: string,
  name: string,
  dimension: 'MASS' | 'COUNT',
  baseUnit: 'KG' | 'UNIT',
) => ({
  id,
  organizationId: organization.id,
  categoryId: null,
  categoryName: null,
  name,
  description: null,
  code: null,
  measurementDimension: dimension,
  baseUnit,
  status: 'ACTIVE',
  createdAt: '2026-12-01T10:00:00Z',
  updatedAt: '2026-12-01T10:00:00Z',
  version: 0,
})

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
            catalogVersion: '2026.12.09',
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

let current: Recipe = recipe

function standard(): Handler {
  return (url, init) => {
    const path = url.pathname
    if (path.endsWith('/recipes/summary')) {
      return json({
        activeRecipes: 1,
        archivedRecipes: 0,
        publishedRecipes: 1,
        activeWithoutProduct: 1,
        activeProductsWithoutRecipe: 4,
        unpublishedChanges: 0,
      })
    }
    if (path.endsWith('/recipes') && init.method === 'GET') return page([listItem])
    if (path.endsWith(`/recipes/${RECIPE_ID}`) && init.method === 'GET') return json(current)
    if (path.endsWith(`/recipes/${RECIPE_ID}/draft`) && init.method === 'PUT') {
      const body = JSON.parse(String(init.body)) as Recipe['draft']
      current = {
        ...current,
        version: current.version + 1,
        hasUnpublishedChanges: true,
        draft: {
          ...current.draft,
          yield: body.yield,
          steps: body.steps,
          items: current.draft.items.map((item) => ({
            ...item,
            quantity: body.items[0]?.quantity ?? item.quantity,
          })),
        },
      }
      return json(current)
    }
    if (path.endsWith(`/recipes/${RECIPE_ID}/versions`) && init.method === 'POST') {
      current = {
        ...current,
        version: current.version + 1,
        currentVersion: 2,
        hasUnpublishedChanges: false,
      }
      return json(
        {
          recipeId: RECIPE_ID,
          number: 2,
          current: true,
          publishedAt: '2026-12-09T10:00:00Z',
          publishedByProfileId: profile.id,
          content: current.draft,
        },
        201,
      )
    }
    if (path.endsWith(`/recipes/${RECIPE_ID}/versions`)) {
      return page([
        {
          number: 1,
          current: true,
          publishedAt: '2026-12-08T10:00:00Z',
          publishedByProfileId: profile.id,
          itemCount: 1,
          yield: { quantity: '8', unit: 'PORTION' },
        },
      ])
    }
    if (path.endsWith('/ingredients')) {
      return page([
        ingredient(FLOUR, 'Farinha de trigo', 'MASS', 'KG'),
        ingredient(EGG, 'Ovo', 'COUNT', 'UNIT'),
      ])
    }
    if (path.endsWith('/products')) return page([])
    return undefined
  }
}

function renderAt(path: string) {
  return render(
    <ThemeProvider defaultMode="light">
      <RouterProvider router={createMemoryRouter(routes, { initialEntries: [path] })} />
    </ThemeProvider>,
  )
}

function writes() {
  return calls.filter(
    (call) => call.url.pathname.includes('/recipes') && call.init.method !== 'GET',
  )
}

describe('Management · Fichas técnicas', () => {
  beforeEach(() => {
    current = recipe
  })
  afterEach(() => {
    vi.unstubAllGlobals()
    window.localStorage.clear()
  })

  it('lista fichas reais com indicadores e oferece criação ao OWNER', async () => {
    mockApi(OWNER, standard())
    renderAt('/app/management/recipes')
    expect(await screen.findByRole('heading', { level: 1, name: 'Fichas técnicas' })).toBeVisible()
    const table = await screen.findByRole('table')
    const row = within(table).getByRole('row', { name: /Pão de fermentação natural/ })
    expect(row).toHaveTextContent('v1 publicada')
    expect(row).toHaveTextContent('Sem produto')
    const metrics = screen.getByRole('region', { name: 'Indicadores de fichas técnicas' })
    await waitFor(() => expect(metrics).toHaveTextContent('4'))
    expect(screen.getByRole('link', { name: /Nova ficha técnica/ })).toBeVisible()
    expect(screen.queryByText(/R\$\s?\d/)).toBeNull()
  })

  it('cozinha lê fichas sem Management e sem botões de escrita', async () => {
    mockApi(KITCHEN, standard())
    renderAt(`/app/management/recipes/${RECIPE_ID}`)
    expect(
      await screen.findByRole('heading', { level: 1, name: 'Pão de fermentação natural' }),
    ).toBeVisible()
    expect(await screen.findByText('1,5 kg')).toBeVisible()
    expect(screen.getByText(/Consulta somente leitura/)).toBeVisible()
    expect(
      screen.queryByRole('button', { name: /Salvar rascunho|Publicar versão|Arquivar/ }),
    ).toBeNull()
    expect(screen.queryByRole('textbox')).toBeNull()
    expect(calls.some((call) => call.url.pathname.endsWith('/ingredients'))).toBe(false)
  })

  it('gerente vê a listagem só para leitura', async () => {
    mockApi(MANAGER, standard())
    renderAt('/app/management/recipes')
    expect(await screen.findByRole('table')).toBeVisible()
    expect(screen.queryByRole('link', { name: /Nova ficha técnica/ })).toBeNull()
    expect(screen.getByText(/Consulta somente leitura/)).toBeVisible()
  })

  it('caixa não tem acesso às fichas e nada é consultado', async () => {
    mockApi(CASHIER, standard())
    renderAt('/app/management/recipes')
    expect(await screen.findByRole('heading', { name: 'Acesso indisponível' })).toBeVisible()
    expect(calls.some((call) => call.url.pathname.includes('/recipes'))).toBe(false)
  })

  it('salva o rascunho em decimal exato e publica com confirmação, If-Match e Idempotency-Key', async () => {
    const user = userEvent.setup()
    mockApi(OWNER, standard())
    renderAt(`/app/management/recipes/${RECIPE_ID}`)
    const quantity = await screen.findByLabelText('Quantidade 1')
    expect(quantity).toHaveValue('1,5')
    expect(screen.getByRole('button', { name: /Publicar versão/ })).toBeDisabled()
    await user.clear(quantity)
    await user.type(quantity, '1,25')
    await user.click(screen.getByRole('button', { name: /Salvar rascunho/ }))
    await screen.findByText('Rascunho salvo, ainda não publicado.')
    const put = writes().find((call) => call.init.method === 'PUT')
    expect(put).toBeDefined()
    const headers = put!.init.headers as Record<string, string>
    expect(headers['If-Match']).toBe('"3"')
    expect(JSON.parse(String(put!.init.body))).toEqual({
      yield: { quantity: '8', unit: 'PORTION' },
      items: [{ ingredientId: FLOUR, quantity: '1.25', unit: 'KG' }],
      steps: ['Misturar', 'Assar'],
      notes: null,
    })
    await user.click(screen.getByRole('button', { name: /Publicar versão/ }))
    const dialog = await screen.findByRole('dialog', { name: 'Publicar versão' })
    expect(dialog).toHaveTextContent('versão 2')
    await user.click(within(dialog).getByRole('button', { name: 'Publicar' }))
    await waitFor(() =>
      expect(writes().some((call) => call.url.pathname.endsWith('/versions'))).toBe(true),
    )
    const post = writes().find((call) => call.url.pathname.endsWith('/versions'))!
    const postHeaders = post.init.headers as Record<string, string>
    expect(postHeaders['If-Match']).toBe('"4"')
    expect(postHeaders['Idempotency-Key']).toMatch(/^brasea-/)
    expect(postHeaders['X-XSRF-TOKEN']).toBeDefined()
  })

  it('valida antes de enviar: contagem fracionada não sai do navegador', async () => {
    const user = userEvent.setup()
    mockApi(OWNER, standard())
    renderAt(`/app/management/recipes/${RECIPE_ID}`)
    await screen.findByLabelText('Quantidade 1')
    await user.click(screen.getByRole('button', { name: 'Adicionar ingrediente' }))
    await user.selectOptions(screen.getByLabelText('Ingrediente 2'), EGG)
    expect(
      Array.from((screen.getByLabelText('Unidade 2') as HTMLSelectElement).options).map(
        (option) => option.value,
      ),
    ).toEqual(['UNIT'])
    await user.type(screen.getByLabelText('Quantidade 2'), '1,5')
    await user.click(screen.getByRole('button', { name: /Salvar rascunho/ }))
    expect(
      await screen.findByText(/contados em unidades aceitam só números inteiros/),
    ).toBeVisible()
    expect(writes()).toHaveLength(0)
  })
})
