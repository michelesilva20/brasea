import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { ThemeProvider } from '@brasea/ui'
import { routes } from '../../../app/router/routes.tsx'
import type { StockBalance, StockMovement } from './inventory-api.ts'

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
  'ingredients.read',
  'inventory.read',
  'inventory.manage',
  'inventory.count',
]
const MANAGER = ['management.access', 'ingredients.read', 'inventory.read', 'inventory.count']
const CASHIER = ['unit.read', 'context.read', 'pos.access']

function balance(id: string, name: string, overrides: Partial<StockBalance> = {}): StockBalance {
  return {
    ingredientId: id,
    unitId: unit.id,
    ingredientName: name,
    ingredientCode: null,
    categoryId: null,
    categoryName: null,
    ingredientStatus: 'ACTIVE',
    measurementDimension: 'MASS',
    baseUnit: 'KG',
    canonicalUnit: 'G',
    onHand: '2500',
    reserved: '0',
    available: '2500',
    onHandInBaseUnit: '2.5',
    lastMovementAt: '2026-12-08T10:00:00Z',
    ...overrides,
  }
}

const flour = balance('i1', 'Farinha de trigo')
const eggs = balance('i2', 'Ovos', {
  measurementDimension: 'COUNT',
  baseUnit: 'UNIT',
  canonicalUnit: 'UNIT',
  onHand: '0',
  available: '0',
  onHandInBaseUnit: '0',
  lastMovementAt: null,
})
const receipt: StockMovement = {
  id: 'm1',
  organizationId: organization.id,
  unitId: unit.id,
  ingredientId: flour.ingredientId,
  ingredientName: flour.ingredientName,
  type: 'RECEIPT',
  quantity: '2.5',
  unit: 'KG',
  delta: '2500',
  balanceAfter: '2500',
  canonicalUnit: 'G',
  reason: null,
  reversesMovementId: null,
  reversedByMovementId: null,
  actorProfileId: profile.id,
  createdAt: '2026-12-08T10:00:00Z',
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
            role: owner
              ? 'OWNER'
              : permissions.includes('management.access')
                ? 'MANAGER'
                : 'CASHIER',
            scope: owner ? 'ORGANIZATION' : 'UNIT',
            catalogVersion: '2026.12.08',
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

function standard(items: StockBalance[], movements: StockMovement[] = [receipt]): Handler {
  return (url, init) => {
    if (url.pathname.endsWith('/inventory/summary')) {
      return json({
        activeIngredients: items.length,
        inStock: 1,
        outOfStock: 1,
        movementsLast7Days: movements.length,
        lossesLast7Days: 0,
      })
    }
    if (url.pathname.endsWith('/inventory/balances')) return page(items)
    if (url.pathname.endsWith('/inventory/movements') && init.method === 'GET') {
      return page(movements)
    }
    if (url.pathname.endsWith('/ingredient-categories')) return page([])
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

function inventoryCalls() {
  return calls.filter((call) => call.url.pathname.includes('/inventory'))
}

describe('Management · Estoque', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    window.localStorage.clear()
  })

  it('mostra saldos reais da unidade na unidade base, sempre com unitId', async () => {
    mockApi(OWNER, standard([flour, eggs]))
    renderAt('/app/management/inventory')
    expect(await screen.findByRole('heading', { level: 1, name: 'Estoque' })).toBeVisible()
    const table = await screen.findByRole('table')
    const row = within(table).getByRole('row', { name: /Farinha de trigo/ })
    expect(row).toHaveTextContent('2,5 kg')
    expect(row).toHaveTextContent('2.500 g')
    expect(within(table).getByRole('row', { name: /Ovos/ })).toHaveTextContent('sem saldo')
    const metrics = screen.getByRole('region', { name: 'Indicadores de estoque' })
    await waitFor(() => expect(metrics).toHaveTextContent('Sem saldo1'))
    expect(inventoryCalls().length).toBeGreaterThan(0)
    expect(inventoryCalls().every((call) => call.url.searchParams.get('unitId') === unit.id)).toBe(
      true,
    )
    // Sidebar da casca e navegação de Management marcam a mesma seção.
    for (const link of screen.getAllByRole('link', { name: 'Estoque' })) {
      expect(link).toHaveAttribute('aria-current', 'page')
    }
  })

  it('registra entrada com quantidade em texto, unidade da dimensão e Idempotency-Key', async () => {
    const user = userEvent.setup()
    let posted: { url: URL; init: RequestInit } | null = null
    const base = standard([flour, eggs])
    mockApi(OWNER, (url, init) => {
      if (url.pathname.endsWith('/inventory/movements') && init.method === 'POST') {
        posted = { url, init }
        return json({ ...receipt, id: 'm2', quantity: '1.5' }, 201)
      }
      return base(url, init)
    })
    renderAt('/app/management/inventory')
    await screen.findByRole('table')
    await user.click(screen.getByRole('button', { name: 'Movimentar Farinha de trigo' }))
    const dialog = await screen.findByRole('dialog', { name: 'Registrar movimentação' })
    const unitSelect = within(dialog).getByLabelText(/^Unidade/)
    expect(
      within(unitSelect)
        .getAllByRole('option')
        .map((option) => option.getAttribute('value')),
    ).toEqual(['MG', 'G', 'KG'])
    await user.type(within(dialog).getByLabelText(/^Quantidade/), '1.1234567')
    await user.click(within(dialog).getByRole('button', { name: 'Registrar' }))
    expect(await within(dialog).findByText(/6 casas decimais/)).toBeVisible()
    expect(posted).toBeNull()
    await user.clear(within(dialog).getByLabelText(/^Quantidade/))
    await user.type(within(dialog).getByLabelText(/^Quantidade/), '1,5')
    await user.click(within(dialog).getByRole('button', { name: 'Registrar' }))
    await waitFor(() => expect(posted).not.toBeNull())
    const sent = posted as unknown as { url: URL; init: RequestInit }
    expect(JSON.parse(String(sent.init.body))).toEqual({
      ingredientId: flour.ingredientId,
      type: 'RECEIPT',
      quantity: '1.5',
      unit: 'KG',
      reason: null,
    })
    expect(sent.url.searchParams.get('unitId')).toBe(unit.id)
    const headers = sent.init.headers as Record<string, string>
    expect(headers['Idempotency-Key']).toMatch(/^brasea-[0-9a-f]{32}$/)
    expect(headers['X-XSRF-TOKEN']).toBeDefined()
    expect(await screen.findByText('Movimentação registrada')).toBeVisible()
  })

  it('contagem de unidades aceita só inteiros e perda exige motivo', async () => {
    const user = userEvent.setup()
    mockApi(OWNER, standard([flour, eggs]))
    renderAt('/app/management/inventory')
    await screen.findByRole('table')
    await user.click(screen.getByRole('button', { name: 'Movimentar Ovos' }))
    const dialog = await screen.findByRole('dialog', { name: 'Registrar movimentação' })
    await user.selectOptions(within(dialog).getByLabelText(/^Tipo/), 'COUNT')
    await user.type(within(dialog).getByLabelText(/^Total contado/), '2.5')
    await user.click(within(dialog).getByRole('button', { name: 'Registrar' }))
    expect(await within(dialog).findByText(/só números inteiros/)).toBeVisible()
    await user.selectOptions(within(dialog).getByLabelText(/^Tipo/), 'LOSS')
    await user.click(within(dialog).getByRole('button', { name: 'Registrar' }))
    expect(await within(dialog).findByText(/pelo menos 3 caracteres/)).toBeVisible()
  })

  it('mostra o conflito do servidor sem alterar nada', async () => {
    const user = userEvent.setup()
    const base = standard([flour])
    mockApi(OWNER, (url, init) => {
      if (url.pathname.endsWith('/inventory/movements') && init.method === 'POST') {
        return json({ code: 'INSUFFICIENT_STOCK', detail: 'x' }, 409)
      }
      return base(url, init)
    })
    renderAt('/app/management/inventory')
    await screen.findByRole('table')
    await user.click(screen.getByRole('button', { name: 'Movimentar Farinha de trigo' }))
    const dialog = await screen.findByRole('dialog', { name: 'Registrar movimentação' })
    await user.selectOptions(within(dialog).getByLabelText(/^Tipo/), 'ADJUSTMENT_OUT')
    await user.type(within(dialog).getByLabelText(/^Quantidade/), '9')
    await user.type(within(dialog).getByLabelText(/^Motivo/), 'Conferência')
    await user.click(within(dialog).getByRole('button', { name: 'Registrar' }))
    expect(await within(dialog).findByText(/não cobre esta saída/)).toBeVisible()
  })

  it('gestor só registra contagem e perda e não vê estorno', async () => {
    const user = userEvent.setup()
    mockApi(MANAGER, standard([flour]))
    renderAt('/app/management/inventory')
    await screen.findByRole('table')
    expect(screen.getByRole('note')).toHaveTextContent('contagens e perdas')
    await user.click(screen.getByRole('button', { name: 'Movimentar Farinha de trigo' }))
    const dialog = await screen.findByRole('dialog', { name: 'Registrar movimentação' })
    expect(
      within(within(dialog).getByLabelText(/^Tipo/))
        .getAllByRole('option')
        .map((option) => option.getAttribute('value')),
    ).toEqual(['LOSS', 'COUNT'])
    await user.click(within(dialog).getByRole('button', { name: 'Cancelar' }))
    await user.click(screen.getByRole('link', { name: 'Movimentações' }))
    expect(await screen.findByRole('heading', { level: 1, name: 'Movimentações' })).toBeVisible()
    await screen.findByRole('table')
    expect(screen.queryByRole('button', { name: /Estornar/ })).not.toBeInTheDocument()
  })

  it('estorna com motivo e Idempotency-Key, uma única vez', async () => {
    const user = userEvent.setup()
    let reversed: RequestInit | null = null
    const base = standard([flour], [receipt, { ...receipt, id: 'm0', reversedByMovementId: 'mx' }])
    mockApi(OWNER, (url, init) => {
      if (url.pathname.endsWith('/movements/m1/reverse')) {
        reversed = init
        return json(
          { ...receipt, id: 'm3', type: 'REVERSAL', delta: '-2500', reversesMovementId: 'm1' },
          201,
        )
      }
      return base(url, init)
    })
    renderAt('/app/management/inventory/movements')
    const table = await screen.findByRole('table')
    expect(within(table).getAllByRole('button', { name: /Estornar/ })).toHaveLength(1)
    expect(within(table).getByText('Estornada')).toBeVisible()
    await user.click(within(table).getByRole('button', { name: /Estornar/ }))
    const dialog = await screen.findByRole('dialog', { name: 'Estornar movimentação' })
    await user.click(within(dialog).getByRole('button', { name: 'Estornar' }))
    expect(await within(dialog).findByText(/pelo menos 3 caracteres/)).toBeVisible()
    await user.type(within(dialog).getByLabelText(/^Motivo do estorno/), 'Lançado em dobro')
    await user.click(within(dialog).getByRole('button', { name: 'Estornar' }))
    await waitFor(() => expect(reversed).not.toBeNull())
    const init = reversed as unknown as RequestInit
    expect(JSON.parse(String(init.body))).toEqual({ reason: 'Lançado em dobro' })
    expect((init.headers as Record<string, string>)['Idempotency-Key']).toBeDefined()
    expect(await screen.findByText('Movimentação estornada')).toBeVisible()
  })

  it('caixa não abre o estoque e nada é pedido ao operations-service', async () => {
    mockApi(CASHIER, () => undefined)
    renderAt('/app/management/inventory')
    await waitFor(() =>
      expect(calls.some((call) => call.url.pathname.endsWith('/context'))).toBe(true),
    )
    await screen.findByText(/não está autorizad|sem permissão|Acesso/i)
    expect(inventoryCalls()).toHaveLength(0)
  })

  it('revogação no servidor não mantém saldos como atuais', async () => {
    mockApi(OWNER, (url) => {
      if (url.pathname.includes('/inventory')) {
        return json({ code: 'BUSINESS_PERMISSION_DENIED' }, 403)
      }
      return undefined
    })
    renderAt('/app/management/inventory')
    expect(await screen.findByText('Acesso ao estoque indisponível')).toBeVisible()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })
})
