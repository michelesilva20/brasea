import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { ThemeProvider } from '@brasea/ui'
import { routes } from '../../../app/router/routes.tsx'
import { parseUnitPrice } from './components/MenuItemModals.tsx'
import { move, orderOf, type Menu, type MenuItem, type MenuItemCost } from './menu-api.ts'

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
  'menu.read',
  'menu.manage',
  'menu.availability',
  'costs.read',
]
const MANAGER = ['management.access', 'menu.read', 'menu.availability']
const CASHIER = ['unit.read', 'context.read', 'pos.access']

const DRINKS = '66666666-6666-4666-8666-666666666666'
const MAINS = '77777777-7777-4777-8777-777777777777'
const COFFEE = '88888888-8888-4888-8888-888888888888'
const JUICE = '99999999-9999-4999-8999-999999999999'
const BURGER = 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa'

const item = (id: string, name: string, categoryId: string, extra: Partial<MenuItem> = {}) =>
  ({
    id,
    unitId: unit.id,
    productId: id.replace(/^./, 'b'),
    productName: name,
    productSku: name.toUpperCase().slice(0, 6),
    categoryId,
    position: 0,
    effectivePrice: { amount: '12.00', currency: 'BRL' },
    priceSource: 'CATALOG',
    catalogPrice: { amount: '12.00', currency: 'BRL' },
    unitPrice: null,
    availability: 'AVAILABLE',
    pauseReason: null,
    hasRecipe: true,
    version: 3,
    updatedAt: '2026-12-11T10:00:00Z',
    ...extra,
  }) satisfies MenuItem

const menu: Menu = {
  unitId: unit.id,
  version: 7,
  sections: [
    {
      categoryId: DRINKS,
      name: 'Bebidas',
      position: 0,
      items: [
        item(COFFEE, 'Café coado', DRINKS, {
          effectivePrice: { amount: '9.50', currency: 'BRL' },
          priceSource: 'UNIT',
          unitPrice: { amount: '9.50', currency: 'BRL' },
        }),
        item(JUICE, 'Suco de laranja', DRINKS, {
          hasRecipe: false,
          availability: 'PAUSED',
          pauseReason: 'Sem laranja',
        }),
      ],
    },
    {
      categoryId: MAINS,
      name: 'Pratos',
      position: 1,
      items: [item(BURGER, 'Hambúrguer', MAINS, { position: 0 })],
    },
  ],
}

const costs: MenuItemCost[] = [
  {
    menuItemId: COFFEE,
    productId: 'b',
    productName: 'Café coado',
    recipeId: 'cccccccc-cccc-4ccc-8ccc-cccccccccccc',
    status: 'COMPLETE',
    missingItems: 0,
    costPerPortion: '2.85',
    priceComparison: { price: '9.50', costPercent: '30.00', grossMargin: '6.65' },
  },
  {
    menuItemId: JUICE,
    productId: 'b',
    productName: 'Suco de laranja',
    recipeId: null,
    status: 'NO_RECIPE',
    missingItems: 0,
    costPerPortion: null,
    priceComparison: null,
  },
]

type Handler = (url: URL, init: RequestInit) => Response | undefined
let calls: Array<{ url: URL; init: RequestInit }> = []

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': status >= 400 ? 'application/problem+json' : 'application/json' },
  })
}

function roleOf(permissions: string[]) {
  if (permissions.includes('organization.update')) return 'OWNER'
  if (permissions.includes('management.access')) return 'MANAGER'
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
            catalogVersion: '2026.12.11',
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

const standard: Handler = (url, init) => {
  const path = url.pathname
  if (path.endsWith('/menu/summary')) {
    return json({
      items: 3,
      paused: 1,
      withUnitPrice: 1,
      activeProductsOffMenu: 2,
      withoutRecipe: 1,
    })
  }
  if (path.endsWith('/menu/candidates')) {
    return json({
      items: [
        {
          productId: 'dddddddd-dddd-4ddd-8ddd-dddddddddddd',
          name: 'Pão de queijo',
          sku: 'PAO-01',
          categoryId: MAINS,
          categoryName: 'Pratos',
          catalogPrice: { amount: '7.00', currency: 'BRL' },
          hasRecipe: false,
        },
      ],
    })
  }
  if (path.endsWith('/menu/items') && init.method === 'POST') {
    return json(
      { items: [item('dddddddd-dddd-4ddd-8ddd-dddddddddddd', 'Pão de queijo', MAINS)] },
      201,
    )
  }
  if (path.endsWith('/remove')) return new Response(null, { status: 204 })
  if (path.endsWith('/pause')) {
    return json(item(COFFEE, 'Café coado', DRINKS, { availability: 'PAUSED', version: 4 }))
  }
  if (path.endsWith('/resume')) return json(item(JUICE, 'Suco de laranja', DRINKS))
  if (path.includes('/menu/items/') && init.method === 'PATCH') {
    return json(item(BURGER, 'Hambúrguer', MAINS, { priceSource: 'UNIT', version: 4 }))
  }
  if (path.endsWith('/menu/order')) return json({ ...menu, version: 8 })
  if (path.endsWith('/menu')) return json(menu)
  if (path.endsWith('/menu-item-costs')) return json({ unitId: unit.id, items: costs })
  if (path.endsWith('/menu-placements')) {
    return json({
      productId: url.searchParams.get('productId'),
      items: [
        {
          unitId: unit.id,
          itemId: COFFEE,
          effectivePrice: { amount: '9.50', currency: 'BRL' },
          priceSource: 'UNIT',
          availability: 'AVAILABLE',
        },
      ],
    })
  }
  return undefined
}

function renderAt(path: string) {
  return render(
    <ThemeProvider defaultMode="light">
      <RouterProvider router={createMemoryRouter(routes, { initialEntries: [path] })} />
    </ThemeProvider>,
  )
}

const menuCalls = () => calls.filter((call) => /\/menu/.test(call.url.pathname))
const writes = () => menuCalls().filter((call) => call.init.method && call.init.method !== 'GET')
const headersOf = (call: { init: RequestInit }) => call.init.headers as Record<string, string>

describe('Management · Cardápio', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    window.localStorage.clear()
  })

  it('proprietário vê seções na ordem da unidade, preço efetivo, origem, ficha e custos', async () => {
    mockApi(OWNER, standard)
    renderAt('/app/management/menu')
    const drinks = await screen.findByRole('list', { name: 'Itens de Bebidas' })
    const coffee = within(drinks).getByRole('listitem', { name: 'Café coado' })
    expect(coffee).toHaveTextContent(/R\$\s9,50/)
    expect(coffee).toHaveTextContent('preço da unidade')
    expect(coffee).toHaveTextContent('30,00%')
    expect(coffee).toHaveTextContent(/R\$\s6,65/)
    const juice = within(drinks).getByRole('listitem', { name: 'Suco de laranja' })
    expect(juice).toHaveTextContent('preço do catálogo')
    expect(juice).toHaveTextContent('sem ficha técnica')
    expect(juice).toHaveTextContent('Pausado · Sem laranja')
    expect(juice).toHaveTextContent('Sem ficha publicada')
    const headings = screen.getAllByRole('heading', { level: 2 }).map((node) => node.textContent)
    expect(headings.findIndex((text) => text?.startsWith('Bebidas'))).toBeLessThan(
      headings.findIndex((text) => text?.startsWith('Pratos')),
    )
    const sidebar = screen.getByRole('complementary', { name: 'Navegação da plataforma' })
    expect(within(sidebar).getByRole('link', { name: 'Cardápio' })).toHaveAttribute(
      'href',
      '/app/management/menu',
    )
    const reads = menuCalls().filter((call) => call.url.pathname.endsWith('/menu'))
    expect(reads[0]!.url.pathname).toBe(
      `/api/v1/operations/organizations/${organization.id}/units/${unit.id}/menu`,
    )
    const costCall = calls.find((call) => call.url.pathname.endsWith('/menu-item-costs'))!
    expect(costCall.url.searchParams.get('unitId')).toBe(unit.id)
  })

  it('valida o preço da unidade em pt-BR e envia decimal textual com If-Match', async () => {
    const user = userEvent.setup()
    mockApi(OWNER, standard)
    renderAt('/app/management/menu')
    await user.click(await screen.findByRole('button', { name: 'Alterar preço de Hambúrguer' }))
    const dialog = await screen.findByRole('dialog')
    const input = within(dialog).getByLabelText(/Preço da unidade/)
    await user.type(input, '12,345')
    await user.click(within(dialog).getByRole('button', { name: 'Salvar preço' }))
    expect(await within(dialog).findByText('Use no máximo duas casas decimais.')).toBeVisible()
    expect(writes()).toHaveLength(0)
    await user.clear(input)
    await user.type(input, '1.234,5')
    await user.click(within(dialog).getByRole('button', { name: 'Salvar preço' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    const patch = writes().find((call) => call.init.method === 'PATCH')!
    expect(patch.url.pathname).toContain(`/menu/items/${BURGER}`)
    expect(JSON.parse(String(patch.init.body))).toEqual({
      unitPrice: { amount: '1234.50', currency: 'BRL' },
    })
    expect(headersOf(patch)['If-Match']).toBe('"3"')
    expect(headersOf(patch)['X-XSRF-TOKEN']).toBeDefined()
  })

  it('volta ao preço do catálogo enviando unitPrice nulo', async () => {
    const user = userEvent.setup()
    mockApi(OWNER, standard)
    renderAt('/app/management/menu')
    await user.click(await screen.findByRole('button', { name: 'Alterar preço de Café coado' }))
    const dialog = await screen.findByRole('dialog')
    expect(within(dialog).getByLabelText(/Preço da unidade/)).toHaveValue('9,50')
    await user.click(within(dialog).getByRole('button', { name: 'Usar preço do catálogo' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    const patch = writes().find((call) => call.init.method === 'PATCH')!
    expect(JSON.parse(String(patch.init.body))).toEqual({ unitPrice: null })
  })

  it('inclui produtos candidatos com Idempotency-Key', async () => {
    const user = userEvent.setup()
    mockApi(OWNER, standard)
    renderAt('/app/management/menu')
    await screen.findByRole('list', { name: 'Itens de Bebidas' })
    await user.click(screen.getByRole('button', { name: 'Incluir produtos' }))
    const dialog = await screen.findByRole('dialog')
    await user.click(await within(dialog).findByRole('checkbox', { name: /Pão de queijo/ }))
    await user.click(within(dialog).getByRole('button', { name: 'Incluir 1' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    const post = writes().find((call) => call.url.pathname.endsWith('/menu/items'))!
    expect(JSON.parse(String(post.init.body))).toEqual({
      productIds: ['dddddddd-dddd-4ddd-8ddd-dddddddddddd'],
    })
    expect(headersOf(post)['Idempotency-Key']).toMatch(/^brasea-/)
    expect(await screen.findByText('1 produto incluído no cardápio')).toBeVisible()
  })

  it('retira um item somente depois da confirmação', async () => {
    const user = userEvent.setup()
    mockApi(OWNER, standard)
    renderAt('/app/management/menu')
    await user.click(await screen.findByRole('button', { name: 'Retirar Hambúrguer do cardápio' }))
    const dialog = await screen.findByRole('dialog')
    expect(writes()).toHaveLength(0)
    await user.click(within(dialog).getByRole('button', { name: 'Retirar' }))
    expect(await screen.findByText('Hambúrguer saiu do cardápio')).toBeVisible()
    const remove = writes().find((call) => call.url.pathname.endsWith('/remove'))!
    expect(remove.url.pathname).toContain(`/menu/items/${BURGER}/remove`)
    expect(headersOf(remove)['Idempotency-Key']).toMatch(/^brasea-/)
  })

  it('reorganiza pelo teclado e envia a ordem completa com a versão do cardápio', async () => {
    const user = userEvent.setup()
    mockApi(OWNER, standard)
    renderAt('/app/management/menu')
    await screen.findByRole('list', { name: 'Itens de Bebidas' })
    await user.click(screen.getByRole('button', { name: 'Organizar ordem' }))
    await user.click(screen.getByRole('button', { name: 'Mover seção Pratos para cima' }))
    await user.click(screen.getByRole('button', { name: 'Mover Suco de laranja para cima' }))
    expect(writes()).toHaveLength(0)
    await user.click(screen.getByRole('button', { name: 'Salvar ordem' }))
    expect(await screen.findByText('Ordem do cardápio salva')).toBeVisible()
    const put = writes().find((call) => call.init.method === 'PUT')!
    expect(headersOf(put)['If-Match']).toBe('"7"')
    expect(JSON.parse(String(put.init.body))).toEqual({
      sections: [
        { categoryId: MAINS, itemIds: [BURGER] },
        { categoryId: DRINKS, itemIds: [JUICE, COFFEE] },
      ],
    })
  })

  it('gestor pausa com motivo e não vê inclusão, preço, retirada nem ordem', async () => {
    const user = userEvent.setup()
    mockApi(MANAGER, standard)
    renderAt('/app/management/menu')
    await user.click(await screen.findByRole('button', { name: 'Pausar Café coado' }))
    expect(screen.queryByRole('button', { name: 'Incluir produtos' })).toBeNull()
    expect(screen.queryByRole('button', { name: /Alterar preço/ })).toBeNull()
    expect(screen.queryByRole('button', { name: /Retirar/ })).toBeNull()
    expect(screen.queryByRole('button', { name: 'Organizar ordem' })).toBeNull()
    const dialog = await screen.findByRole('dialog')
    await user.type(within(dialog).getByLabelText(/Motivo/), 'Máquina em manutenção')
    await user.click(within(dialog).getByRole('button', { name: 'Pausar' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    const pause = writes().find((call) => call.url.pathname.endsWith('/pause'))!
    expect(JSON.parse(String(pause.init.body))).toEqual({ reason: 'Máquina em manutenção' })
    expect(headersOf(pause)['Idempotency-Key']).toMatch(/^brasea-/)
    expect(calls.some((call) => call.url.pathname.endsWith('/menu-item-costs'))).toBe(false)
    await user.click(screen.getByRole('button', { name: 'Retomar Suco de laranja' }))
    await waitFor(() =>
      expect(writes().some((call) => call.url.pathname.endsWith('/resume'))).toBe(true),
    )
  })

  it('caixa não abre o cardápio e nada é pedido ao operations-service', async () => {
    mockApi(CASHIER, () => undefined)
    renderAt('/app/management/menu')
    await waitFor(() =>
      expect(calls.some((call) => call.url.pathname.endsWith('/context'))).toBe(true),
    )
    await screen.findByText(/não está autorizad|sem permissão|Acesso/i)
    expect(menuCalls()).toHaveLength(0)
  })

  it('Identity indisponível mostra erro sem dados antigos', async () => {
    mockApi(OWNER, (url) =>
      url.pathname.includes('/menu') ? json({ code: 'IDENTITY_UNAVAILABLE' }, 503) : undefined,
    )
    renderAt('/app/management/menu')
    expect(await screen.findByText('Cardápio indisponível')).toBeVisible()
    expect(screen.getByText(/não respondeu\. Nada foi alterado/)).toBeVisible()
    expect(screen.queryByRole('list', { name: 'Itens de Bebidas' })).toBeNull()
  })

  it('cardápio vazio convida o proprietário a incluir produtos', async () => {
    mockApi(OWNER, (url, init) =>
      url.pathname.endsWith('/menu')
        ? json({ unitId: unit.id, version: 0, sections: [] })
        : standard(url, init),
    )
    renderAt('/app/management/menu')
    expect(await screen.findByText('O cardápio desta unidade está vazio')).toBeVisible()
  })

  it('página de produtos mostra as unidades em que o produto está no cardápio', async () => {
    const user = userEvent.setup()
    mockApi(OWNER, (url, init) =>
      url.pathname.endsWith('/products')
        ? json({
            items: [
              {
                id: COFFEE,
                organizationId: organization.id,
                categoryId: DRINKS,
                categoryName: 'Bebidas',
                name: 'Café coado',
                sku: 'CAFE-01',
                description: null,
                basePrice: { amount: '12.00', currency: 'BRL' },
                status: 'ACTIVE',
                version: 0,
                createdAt: '2026-12-11T10:00:00Z',
                updatedAt: '2026-12-11T10:00:00Z',
              },
            ],
            page: 0,
            size: 12,
            totalElements: 1,
            totalPages: 1,
          })
        : standard(url, init),
    )
    renderAt('/app/management/products')
    await user.click(await screen.findByRole('button', { name: 'Cardápios com Café coado' }))
    const list = await screen.findByRole('list', { name: 'Unidades com o produto' })
    expect(list).toHaveTextContent('Unidade Centro')
    expect(list).toHaveTextContent(/R\$\s9,50/)
    const call = calls.find((entry) => entry.url.pathname.endsWith('/menu-placements'))!
    expect(call.url.searchParams.get('productId')).toBe(COFFEE)
    expect(call.url.searchParams.has('unitId')).toBe(false)
  })
})

describe('Cardápio · regras locais', () => {
  it('converte o preço da unidade sem float e recusa zero, negativo e mais de duas casas', () => {
    expect(parseUnitPrice('42,9')).toEqual({ ok: true, amount: '42.90' })
    expect(parseUnitPrice('R$ 1.234,56')).toEqual({ ok: true, amount: '1234.56' })
    expect(parseUnitPrice('0,00').ok).toBe(false)
    expect(parseUnitPrice('-3').ok).toBe(false)
    expect(parseUnitPrice('1,999').ok).toBe(false)
    expect(parseUnitPrice('1000000').ok).toBe(false)
    expect(parseUnitPrice('').ok).toBe(false)
  })

  it('move e orderOf preservam todos os itens', () => {
    expect(move(['a', 'b', 'c'], 2, 0)).toEqual(['c', 'a', 'b'])
    expect(move(['a', 'b'], 0, 5)).toEqual(['a', 'b'])
    expect(orderOf(menu)).toEqual([
      { categoryId: DRINKS, itemIds: [COFFEE, JUICE] },
      { categoryId: MAINS, itemIds: [BURGER] },
    ])
  })
})
