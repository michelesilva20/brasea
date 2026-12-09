import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { ThemeProvider } from '@brasea/ui'
import { routes } from '../../../app/router/routes.tsx'
import type { Ingredient, IngredientCategory } from './ingredients-api.ts'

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
  'unit.create',
  'membership.read',
  'management.access',
  'catalog.read',
  'catalog.manage',
  'ingredients.read',
  'ingredients.manage',
]
const MANAGER = [
  'organization.read',
  'membership.read',
  'management.access',
  'catalog.read',
  'ingredients.read',
]
const CATALOG_ONLY = ['organization.update', 'management.access', 'catalog.read', 'catalog.manage']
const CASHIER = ['unit.read', 'context.read', 'pos.access']

const dry: IngredientCategory = category('ic-dry', 'Secos', 'ACTIVE', 1)
const old: IngredientCategory = category('ic-old', 'Sazonais', 'ARCHIVED', 0)

function category(
  id: string,
  name: string,
  status: IngredientCategory['status'],
  count: number,
): IngredientCategory {
  return {
    id,
    organizationId: organization.id,
    name,
    description: null,
    status,
    activeIngredientCount: count,
    createdAt: '2026-12-03T10:00:00Z',
    updatedAt: '2026-12-03T10:00:00Z',
    version: 0,
  }
}

function ingredient(
  id: string,
  name: string,
  dimension: Ingredient['measurementDimension'],
  unitCode: Ingredient['baseUnit'],
  overrides: Partial<Ingredient> = {},
): Ingredient {
  return {
    id,
    organizationId: organization.id,
    categoryId: dry.id,
    categoryName: dry.name,
    name,
    description: null,
    code: null,
    measurementDimension: dimension,
    baseUnit: unitCode,
    status: 'ACTIVE',
    createdAt: '2026-12-03T10:00:00Z',
    updatedAt: '2026-12-03T10:00:00Z',
    version: 1,
    ...overrides,
  }
}

type Handler = (url: URL, init: RequestInit) => Response | undefined

let calls: Array<{ url: URL; init: RequestInit }> = []

function mockApi(permissions: string[], operations: Handler, options: { profile?: number } = {}) {
  calls = []
  vi.stubGlobal(
    'fetch',
    vi.fn((input: RequestInfo | URL, init: RequestInit = {}) => {
      const url = new URL(String(input), 'http://localhost')
      calls.push({ url, init })
      const path = url.pathname
      if (path.endsWith('/api/v1/auth/session')) {
        return Promise.resolve(
          json({ authenticated: true, subject: 'ana', displayName: 'Ana Costa' }),
        )
      }
      if (path.endsWith('/profiles/me')) {
        return Promise.resolve(
          options.profile ? json({ code: 'IDENTITY_UNAVAILABLE' }, options.profile) : json(profile),
        )
      }
      if (path.startsWith('/api/v1/operations/')) {
        return Promise.resolve(operations(url, init) ?? json({ code: 'X' }, 404))
      }
      if (path.endsWith('/organizations')) return Promise.resolve(json([organization]))
      if (path.endsWith('/context')) {
        const owner = permissions.includes('organization.update')
        return Promise.resolve(
          json({
            profileId: profile.id,
            organizationId: organization.id,
            unitId: owner ? null : unit.id,
            role: owner
              ? 'OWNER'
              : permissions.includes('management.access')
                ? 'MANAGER'
                : 'CASHIER',
            scope: owner ? 'ORGANIZATION' : 'UNIT',
            catalogVersion: '2026.12.03',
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

function page<T>(items: T[], total = items.length, current = 0, size = 12) {
  return json({
    items,
    page: current,
    size,
    totalElements: total,
    totalPages: Math.ceil(total / size),
  })
}

function standard(items: Ingredient[]): Handler {
  return (url) => {
    if (url.pathname.endsWith('/ingredients/summary')) {
      return json({
        totalIngredients: items.length,
        activeIngredients: items.filter((item) => item.status === 'ACTIVE').length,
        archivedIngredients: items.filter((item) => item.status === 'ARCHIVED').length,
        activeCategories: 1,
        activeByDimension: { MASS: 2, VOLUME: 1, COUNT: 0 },
      })
    }
    if (url.pathname.endsWith('/ingredient-categories')) return page([dry, old])
    if (url.pathname.endsWith('/ingredients')) {
      const search = url.searchParams.get('search')?.toLowerCase() ?? ''
      return page(items.filter((item) => item.name.toLowerCase().includes(search)))
    }
    return undefined
  }
}

function renderAt(path: string, mode: 'light' | 'dark' = 'light') {
  return render(
    <ThemeProvider defaultMode={mode}>
      <RouterProvider router={createMemoryRouter(routes, { initialEntries: [path] })} />
    </ThemeProvider>,
  )
}

function operationCalls() {
  return calls.filter((call) => call.url.pathname.startsWith('/api/v1/operations/'))
}

const flour = ingredient('i1', 'Farinha de trigo', 'MASS', 'KG', { code: 'FAR-01' })
const milk = ingredient('i2', 'Leite integral', 'VOLUME', 'L')

describe('Management · Ingredientes', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    window.localStorage.clear()
  })

  it('lista ingredientes reais com indicadores, medida e alternância tabela e cards', async () => {
    const user = userEvent.setup()
    mockApi(OWNER, standard([flour, milk]))
    renderAt('/app/management/ingredients')
    expect(await screen.findByRole('heading', { level: 1, name: 'Ingredientes' })).toBeVisible()
    const table = await screen.findByRole('table')
    const row = within(table).getByRole('row', { name: /Farinha de trigo/ })
    expect(row).toHaveTextContent('FAR-01')
    expect(row).toHaveTextContent('Massa')
    expect(within(row).getByLabelText('Unidade base quilograma (kg)')).toHaveTextContent('kg')
    expect(within(table).getByRole('row', { name: /Leite integral/ })).toHaveTextContent('Volume')
    expect(await screen.findByRole('heading', { name: 'Ativos por massa' })).toBeVisible()
    const metrics = screen.getByRole('region', { name: 'Indicadores de ingredientes' })
    await waitFor(() => expect(metrics).toHaveTextContent('Ativos por volume1'))
    expect(screen.getByRole('button', { name: 'Novo ingrediente' })).toBeVisible()
    await user.click(screen.getByRole('button', { name: 'Cards' }))
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
    expect(screen.getByRole('list', { name: 'Ingredientes em cards' })).toHaveTextContent(
      'Farinha de trigo',
    )
    expect(window.localStorage.getItem('brasea.ingredients.view')).toBe('cards')
    expect(operationCalls().some((call) => call.url.searchParams.get('unitId'))).toBe(false)
    expect(operationCalls().every((call) => !call.url.pathname.includes('/products'))).toBe(true)
  })

  it('restringe as unidades pela dimensão nos filtros e envia tudo ao servidor', async () => {
    const user = userEvent.setup()
    mockApi(OWNER, standard([flour, milk]))
    renderAt('/app/management/ingredients')
    await screen.findByRole('table')
    const unitFilter = screen.getByLabelText('Unidade base')
    await user.selectOptions(unitFilter, 'KG')
    await user.selectOptions(screen.getByLabelText('Dimensão'), 'VOLUME')
    expect(unitFilter).toHaveValue('')
    const options = within(unitFilter)
      .getAllByRole('option')
      .map((option) => option.getAttribute('value'))
    expect(options).toEqual(['', 'ML', 'L'])
    await user.selectOptions(unitFilter, 'L')
    await user.selectOptions(screen.getByLabelText('Categoria'), dry.id)
    await user.selectOptions(screen.getByLabelText('Status'), 'ALL')
    await user.selectOptions(screen.getByLabelText('Ordenar por'), 'code,asc')
    await waitFor(() =>
      expect(
        calls.some(
          (call) =>
            call.url.pathname.endsWith('/ingredients') &&
            call.url.searchParams.get('dimension') === 'VOLUME' &&
            call.url.searchParams.get('baseUnit') === 'L' &&
            call.url.searchParams.get('categoryId') === dry.id &&
            call.url.searchParams.get('status') === 'ALL' &&
            call.url.searchParams.get('sort') === 'code,asc',
        ),
      ).toBe(true),
    )
    await user.type(screen.getByLabelText('Buscar por nome ou código'), 'zzz')
    expect(await screen.findByText('Nenhum ingrediente corresponde aos filtros')).toBeVisible()
    await user.click(screen.getAllByRole('button', { name: 'Limpar filtros' })[0]!)
    expect(screen.getByLabelText('Dimensão')).toHaveValue('')
    expect(await screen.findByText('Farinha de trigo')).toBeVisible()
  })

  it('cria com dimensão que restringe a unidade e Idempotency-Key', async () => {
    const user = userEvent.setup()
    const items = [flour]
    const base = standard(items)
    mockApi(OWNER, (url, init) => {
      if (init.method === 'POST' && url.pathname.endsWith('/ingredients')) {
        const body = JSON.parse(String(init.body)) as Ingredient
        const created = ingredient('i9', body.name, body.measurementDimension, body.baseUnit, {
          code: body.code,
          categoryId: body.categoryId,
          categoryName: body.categoryId ? dry.name : null,
          version: 0,
        })
        items.push(created)
        return json(created, 201)
      }
      return base(url, init)
    })
    renderAt('/app/management/ingredients')
    await user.click(await screen.findByRole('button', { name: 'Novo ingrediente' }))
    const dialog = await screen.findByRole('dialog', { name: 'Novo ingrediente' })
    await user.click(within(dialog).getByRole('button', { name: 'Criar ingrediente' }))
    expect(await within(dialog).findByText('Use pelo menos 2 caracteres.')).toBeVisible()
    const unitSelect = within(dialog).getByLabelText(/^Unidade base/)
    expect(unitSelect).toHaveValue('G')
    await user.selectOptions(within(dialog).getByLabelText(/^Dimensão de medida/), 'VOLUME')
    expect(unitSelect).toHaveValue('ML')
    expect(
      within(unitSelect)
        .getAllByRole('option')
        .map((option) => option.getAttribute('value')),
    ).toEqual(['ML', 'L'])
    await user.selectOptions(unitSelect, 'L')
    await user.type(within(dialog).getByLabelText(/^Nome/), '  Azeite   extravirgem ')
    await user.type(within(dialog).getByLabelText(/^Código/), 'azt-1')
    await user.selectOptions(within(dialog).getByLabelText(/^Categoria/), dry.id)
    await user.click(within(dialog).getByRole('button', { name: 'Criar ingrediente' }))
    expect(await screen.findByText('Ingrediente criado')).toBeVisible()
    const post = calls.find((call) => call.init.method === 'POST')!
    expect((post.init.headers as Record<string, string>)['Idempotency-Key']).toMatch(
      /^brasea-[0-9a-f]{32}$/,
    )
    expect((post.init.headers as Record<string, string>)['X-XSRF-TOKEN']).toBeDefined()
    expect(JSON.parse(String(post.init.body))).toEqual({
      name: 'Azeite extravirgem',
      code: 'AZT-1',
      categoryId: dry.id,
      description: null,
      measurementDimension: 'VOLUME',
      baseUnit: 'L',
    })
    expect(await screen.findByText('Azeite extravirgem')).toBeVisible()
    // Formulário longo digitado caractere a caractere: o limite padrão de 5 s é curto.
  }, 20_000)

  it('edita só dentro da dimensão, com If-Match e sem enviar a dimensão', async () => {
    const user = userEvent.setup()
    const base = standard([flour])
    mockApi(OWNER, (url, init) => {
      if (init.method === 'PATCH') {
        return json({ code: 'MEASUREMENT_DIMENSION_IMMUTABLE', status: 409 }, 409)
      }
      return base(url, init)
    })
    renderAt('/app/management/ingredients')
    await user.click(await screen.findByRole('button', { name: 'Editar Farinha de trigo' }))
    const dialog = await screen.findByRole('dialog', { name: 'Editar ingrediente' })
    const dimension = within(dialog).getByLabelText(/^Dimensão de medida/)
    expect(dimension).toHaveAttribute('readonly')
    expect(dimension).toHaveValue('Massa')
    const unitSelect = within(dialog).getByLabelText(/^Unidade base/)
    expect(
      within(unitSelect)
        .getAllByRole('option')
        .map((option) => option.getAttribute('value')),
    ).toEqual(['MG', 'G', 'KG'])
    await user.selectOptions(unitSelect, 'G')
    await user.click(within(dialog).getByRole('button', { name: 'Salvar alterações' }))
    expect(await within(dialog).findByText(/A dimensão de medida não muda/)).toBeVisible()
    const patch = calls.find((call) => call.init.method === 'PATCH')!
    expect((patch.init.headers as Record<string, string>)['If-Match']).toBe('"1"')
    expect(JSON.parse(String(patch.init.body))).toEqual({ baseUnit: 'G' })
  })

  it('arquiva com confirmação e sem linguagem de exclusão', async () => {
    const user = userEvent.setup()
    const items = [flour]
    const base = standard(items)
    mockApi(OWNER, (url, init) => {
      if (init.method === 'POST' && url.pathname.endsWith('/archive')) {
        items[0] = { ...items[0]!, status: 'ARCHIVED', version: 2 }
        return json(items[0])
      }
      return base(url, init)
    })
    renderAt('/app/management/ingredients')
    await user.click(await screen.findByRole('button', { name: 'Arquivar Farinha de trigo' }))
    const dialog = await screen.findByRole('dialog', { name: 'Arquivar ingrediente' })
    expect(dialog).toHaveTextContent('Nada é excluído')
    expect(dialog).not.toHaveTextContent(/excluir permanentemente/i)
    await user.click(within(dialog).getByRole('button', { name: 'Arquivar' }))
    expect(await screen.findByText('Ingrediente arquivado')).toBeVisible()
    const archive = calls.find((call) => call.url.pathname.endsWith('/archive'))!
    expect((archive.init.headers as Record<string, string>)['If-Match']).toBe('"1"')
  })

  it('gestor consulta somente leitura com a unidade do contexto', async () => {
    mockApi(MANAGER, standard([flour]))
    renderAt('/app/management/ingredients')
    expect(await screen.findByText('Farinha de trigo')).toBeVisible()
    expect(screen.queryByRole('button', { name: 'Novo ingrediente' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Editar/ })).not.toBeInTheDocument()
    expect(screen.getByRole('note')).toHaveTextContent('somente leitura')
    const operations = operationCalls()
    expect(operations.length).toBeGreaterThan(0)
    expect(operations.every((call) => call.url.searchParams.get('unitId') === unit.id)).toBe(true)
  })

  it('caixa não abre ingredientes e nada é pedido ao operations-service', async () => {
    mockApi(CASHIER, () => json({ code: 'ACCESS_DENIED' }, 403))
    renderAt('/app/management/ingredients')
    expect(await screen.findByText('Acesso indisponível')).toBeVisible()
    expect(operationCalls()).toHaveLength(0)
  })

  it('catálogo sem ingredients.read não mostra a seção nem abre a rota', async () => {
    mockApi(CATALOG_ONLY, () => page([]))
    renderAt('/app/management/ingredients')
    expect(await screen.findByText('Acesso indisponível')).toBeVisible()
    expect(operationCalls().some((call) => call.url.pathname.includes('/ingredient'))).toBe(false)
  })

  it('o índice de Management leva a ingredientes quando o catálogo não é autorizado', async () => {
    mockApi(['organization.update', 'management.access', 'ingredients.read'], standard([milk]))
    renderAt('/app/management')
    expect(await screen.findByRole('heading', { level: 1, name: 'Ingredientes' })).toBeVisible()
    const nav = screen.getByRole('navigation', { name: 'Management' })
    expect(within(nav).queryByRole('link', { name: 'Produtos' })).not.toBeInTheDocument()
    expect(within(nav).getByRole('link', { name: 'Ingredientes' })).toBeVisible()
  })

  it('revogação no servidor não mantém dados como atuais', async () => {
    mockApi(OWNER, (url) =>
      url.pathname.endsWith('/ingredients')
        ? json({ code: 'ACCESS_DENIED' }, 403)
        : standard([])(url, {}),
    )
    renderAt('/app/management/ingredients')
    expect(await screen.findByText('Acesso aos ingredientes indisponível')).toBeVisible()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Tentar de novo' })).not.toBeInTheDocument()
  })

  it('identity indisponível no operations mostra erro com nova tentativa', async () => {
    mockApi(OWNER, (url) =>
      url.pathname.endsWith('/ingredients')
        ? json({ code: 'IDENTITY_UNAVAILABLE' }, 503)
        : standard([])(url, {}),
    )
    renderAt('/app/management/ingredients', 'dark')
    expect(await screen.findByText('Ingredientes indisponíveis')).toBeVisible()
    expect(screen.getByRole('button', { name: 'Tentar de novo' })).toBeVisible()
    expect(document.documentElement.dataset['theme']).toBe('dark')
  })

  it('identity fora do ar no perfil não deixa a área carregando sem fim', async () => {
    mockApi(OWNER, standard([flour]), { profile: 503 })
    renderAt('/app/management/ingredients')
    expect(await screen.findByText('Contexto indisponível')).toBeVisible()
    expect(screen.queryByText('Carregando o contexto autorizado.')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Tentar de novo' })).toBeVisible()
    expect(operationCalls()).toHaveLength(0)
  })
})

describe('Management · Categorias de ingrediente', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    window.localStorage.clear()
  })

  it('lista com contagem real e explica a categoria em uso', async () => {
    const user = userEvent.setup()
    mockApi(OWNER, standard([]))
    renderAt('/app/management/ingredient-categories')
    expect(
      await screen.findByRole('heading', { level: 1, name: 'Categorias de ingrediente' }),
    ).toBeVisible()
    expect(await screen.findByRole('heading', { name: 'Secos' })).toBeVisible()
    expect(screen.getByRole('heading', { name: 'Secos' }).closest('article')).toHaveTextContent(
      '1 ingrediente ativo',
    )
    await user.click(screen.getByRole('button', { name: 'Arquivar Secos' }))
    const dialog = await screen.findByRole('dialog', { name: 'Arquivar categoria' })
    expect(dialog).toHaveTextContent('Arquive ou mova esses ingredientes antes')
    await user.click(within(dialog).getByRole('button', { name: 'Entendi' }))
    expect(calls.some((call) => call.url.pathname.endsWith('/archive'))).toBe(false)
    expect(screen.getByRole('button', { name: 'Reativar Sazonais' })).toBeVisible()
    expect(calls.some((call) => call.url.pathname.endsWith('/categories'))).toBe(false)
  })

  it('cria categoria e mostra o conflito de nome vindo da API', async () => {
    const user = userEvent.setup()
    const base = standard([])
    mockApi(OWNER, (url, init) => {
      if (init.method === 'POST') {
        return json({ code: 'INGREDIENT_CATEGORY_NAME_CONFLICT', status: 409 }, 409)
      }
      return base(url, init)
    })
    renderAt('/app/management/ingredient-categories')
    await user.click(await screen.findByRole('button', { name: 'Nova categoria' }))
    const dialog = await screen.findByRole('dialog', { name: 'Nova categoria de ingrediente' })
    await user.type(within(dialog).getByLabelText(/^Nome/), 'Secos')
    await user.click(within(dialog).getByRole('button', { name: 'Criar categoria' }))
    expect(
      await within(dialog).findByText('Já existe uma categoria de ingrediente com este nome.'),
    ).toBeVisible()
    const post = calls.find((call) => call.init.method === 'POST')!
    expect(post.url.pathname.endsWith('/ingredient-categories')).toBe(true)
    expect((post.init.headers as Record<string, string>)['Idempotency-Key']).toBeTruthy()
  })
})

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': status >= 400 ? 'application/problem+json' : 'application/json' },
  })
}
