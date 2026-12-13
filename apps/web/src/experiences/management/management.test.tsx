import { act, render, renderHook, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { ThemeProvider } from '@brasea/ui'
import { routes } from '../../app/router/routes.tsx'
import type { CatalogResult, Category, Product } from './catalog-api.ts'
import { useRemote } from './useCatalog.ts'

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
]
const MANAGER = ['organization.read', 'membership.read', 'management.access', 'catalog.read']
const CASHIER = ['unit.read', 'context.read', 'pos.access']

const grill: Category = category('c-grill', 'Grelhados', 'ACTIVE', 1)
const old: Category = category('c-old', 'Sazonais', 'ARCHIVED', 0)

function category(id: string, name: string, status: Category['status'], count: number): Category {
  return {
    id,
    organizationId: organization.id,
    name,
    description: null,
    status,
    activeProductCount: count,
    createdAt: '2026-12-01T10:00:00Z',
    updatedAt: '2026-12-01T10:00:00Z',
    version: 0,
  }
}

function product(
  id: string,
  name: string,
  sku: string,
  amount: string,
  status: Product['status'] = 'ACTIVE',
): Product {
  return {
    id,
    organizationId: organization.id,
    categoryId: grill.id,
    categoryName: grill.name,
    name,
    description: null,
    sku,
    basePrice: { amount, currency: 'BRL' },
    status,
    createdAt: '2026-12-01T10:00:00Z',
    updatedAt: '2026-12-01T10:00:00Z',
    version: 2,
  }
}

type Handler = (url: URL, init: RequestInit) => Response | Promise<Response> | undefined

let calls: Array<{ url: URL; init: RequestInit }> = []

function mockApi(permissions: string[], catalog: Handler) {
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
      if (path.endsWith('/profiles/me')) return Promise.resolve(json(profile))
      if (path.startsWith('/api/v1/operations/')) {
        return Promise.resolve(catalog(url, init) ?? json({ code: 'X' }, 404))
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
            catalogVersion: '2026.11.30',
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

function standardCatalog(items: Product[]): Handler {
  return (url) => {
    if (url.pathname.endsWith('/catalog/summary')) {
      return json({
        totalProducts: items.length,
        activeProducts: items.length,
        archivedProducts: 0,
        activeCategories: 1,
      })
    }
    if (url.pathname.endsWith('/categories')) return page([grill, old])
    if (url.pathname.endsWith('/products')) {
      const search = url.searchParams.get('search')?.toLowerCase() ?? ''
      return page(items.filter((item) => `${item.name} ${item.sku}`.toLowerCase().includes(search)))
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

describe('Management · Produtos', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    window.localStorage.clear()
  })

  beforeAll(async () => {
    await import('./pages/ProductsPage.tsx')
  })

  it('lista produtos reais, indicadores e alterna tabela e cards', async () => {
    const user = userEvent.setup()
    mockApi(OWNER, standardCatalog([product('p1', 'Picanha na brasa', 'PIC-1', '89.90')]))
    renderAt('/app/management/products')
    expect(await screen.findByRole('heading', { level: 1, name: 'Produtos' })).toBeVisible()
    const table = await screen.findByRole('table')
    expect(within(table).getByText('Picanha na brasa')).toBeVisible()
    expect(within(table).getByText('PIC-1')).toBeVisible()
    expect(within(table).getByText(/89,90/)).toBeVisible()
    expect(await screen.findByRole('heading', { name: 'Total de produtos' })).toBeVisible()
    expect(screen.getByRole('button', { name: 'Novo produto' })).toBeVisible()
    await user.click(screen.getByRole('button', { name: 'Cards' }))
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
    expect(screen.getByRole('list', { name: 'Produtos em cards' })).toHaveTextContent(
      'Picanha na brasa',
    )
    expect(window.localStorage.getItem('brasea.catalog.view')).toBe('cards')
    expect(calls.some((call) => call.url.searchParams.get('unitId'))).toBe(false)
  })

  it('pesquisa e filtra pelo servidor, com estado vazio e limpeza', async () => {
    const user = userEvent.setup()
    mockApi(
      OWNER,
      standardCatalog([
        product('p1', 'Picanha', 'PIC-1', '89.90'),
        product('p2', 'Fraldinha', 'FRD-2', '64.00'),
      ]),
    )
    renderAt('/app/management/products')
    await screen.findByText('Fraldinha')
    await user.type(screen.getByLabelText('Buscar por nome ou SKU'), 'zzz')
    expect(await screen.findByText('Nenhum produto corresponde aos filtros')).toBeVisible()
    expect(calls.some((call) => call.url.searchParams.get('search') === 'zzz')).toBe(true)
    await user.click(screen.getAllByRole('button', { name: 'Limpar filtros' })[0]!)
    expect(await screen.findByText('Fraldinha')).toBeVisible()
    await user.selectOptions(screen.getByLabelText('Status'), 'ARCHIVED')
    await user.selectOptions(screen.getByLabelText('Ordenar por'), 'basePrice,desc')
    await user.selectOptions(screen.getByLabelText('Categoria'), grill.id)
    await waitFor(() =>
      expect(
        calls.some(
          (call) =>
            call.url.searchParams.get('status') === 'ARCHIVED' &&
            call.url.searchParams.get('sort') === 'basePrice,desc' &&
            call.url.searchParams.get('categoryId') === grill.id,
        ),
      ).toBe(true),
    )
  })

  it('cria produto com Idempotency-Key e mostra sucesso só depois da API', async () => {
    const user = userEvent.setup()
    const items = [product('p1', 'Picanha', 'PIC-1', '89.90')]
    const base = standardCatalog(items)
    mockApi(OWNER, (url, init) => {
      if (init.method === 'POST' && url.pathname.endsWith('/products')) {
        const body = JSON.parse(String(init.body)) as {
          name: string
          sku: string
          basePrice: { amount: string }
        }
        const created = product('p9', body.name, body.sku, body.basePrice.amount)
        items.push(created)
        return json(created, 201)
      }
      return base(url, init)
    })
    renderAt('/app/management/products')
    await user.click(await screen.findByRole('button', { name: 'Novo produto' }))
    const dialog = await screen.findByRole('dialog', { name: 'Novo produto' })
    await user.click(within(dialog).getByRole('button', { name: 'Criar produto' }))
    expect(await within(dialog).findByText('Use pelo menos 2 caracteres.')).toBeVisible()
    await user.type(within(dialog).getByLabelText(/^Nome/), 'Costela braseada')
    await user.type(within(dialog).getByLabelText(/^SKU/), 'cst-10')
    await user.type(within(dialog).getByLabelText(/^Preço base/), '72,5')
    await user.click(within(dialog).getByRole('button', { name: 'Criar produto' }))
    expect(await screen.findByText('Produto criado')).toBeVisible()
    const post = calls.find((call) => call.init.method === 'POST')!
    expect((post.init.headers as Record<string, string>)['Idempotency-Key']).toMatch(
      /^brasea-[0-9a-f]{32}$/,
    )
    expect(JSON.parse(String(post.init.body))).toEqual({
      name: 'Costela braseada',
      sku: 'CST-10',
      categoryId: grill.id,
      description: null,
      basePrice: { amount: '72.50', currency: 'BRL' },
    })
    expect(await screen.findByText('Costela braseada')).toBeVisible()
    // Digita o formulário inteiro; sob a suíte completa com um worker passa de 5 s.
  }, 20_000)

  it('mostra o conflito de versão sem sobrescrever', async () => {
    const user = userEvent.setup()
    const base = standardCatalog([product('p1', 'Picanha', 'PIC-1', '89.90')])
    mockApi(OWNER, (url, init) => {
      if (init.method === 'PATCH') return json({ code: 'VERSION_CONFLICT', status: 412 }, 412)
      return base(url, init)
    })
    renderAt('/app/management/products')
    await user.click(await screen.findByRole('button', { name: 'Editar Picanha' }))
    const dialog = await screen.findByRole('dialog', { name: 'Editar produto' })
    const price = within(dialog).getByLabelText(/^Preço base/)
    await user.clear(price)
    await user.type(price, '95,00')
    await user.click(within(dialog).getByRole('button', { name: 'Salvar alterações' }))
    expect(await within(dialog).findByText(/Outra alteração chegou antes/)).toBeVisible()
    const patch = calls.find((call) => call.init.method === 'PATCH')!
    expect((patch.init.headers as Record<string, string>)['If-Match']).toBe('"2"')
    expect(JSON.parse(String(patch.init.body))).toEqual({
      basePrice: { amount: '95.00', currency: 'BRL' },
    })
  })

  it('arquiva com confirmação e linguagem de arquivamento', async () => {
    const user = userEvent.setup()
    const items = [product('p1', 'Picanha', 'PIC-1', '89.90')]
    const base = standardCatalog(items)
    mockApi(OWNER, (url, init) => {
      if (init.method === 'POST' && url.pathname.endsWith('/archive')) {
        items[0] = { ...items[0]!, status: 'ARCHIVED', version: 3 }
        return json(items[0])
      }
      return base(url, init)
    })
    renderAt('/app/management/products')
    await user.click(await screen.findByRole('button', { name: 'Arquivar Picanha' }))
    const dialog = await screen.findByRole('dialog', { name: 'Arquivar produto' })
    expect(dialog).toHaveTextContent('Nada é excluído')
    expect(dialog).not.toHaveTextContent(/excluir permanentemente/i)
    await user.click(within(dialog).getByRole('button', { name: 'Arquivar' }))
    expect(await screen.findByText('Produto arquivado')).toBeVisible()
    const archive = calls.find((call) => call.url.pathname.endsWith('/archive'))!
    expect((archive.init.headers as Record<string, string>)['If-Match']).toBe('"2"')
  })

  it('gestor consulta somente leitura com a unidade do contexto', async () => {
    mockApi(MANAGER, standardCatalog([product('p1', 'Picanha', 'PIC-1', '89.90')]))
    renderAt('/app/management/products')
    expect(await screen.findByText('Picanha')).toBeVisible()
    expect(screen.queryByRole('button', { name: 'Novo produto' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Editar/ })).not.toBeInTheDocument()
    expect(screen.getByRole('note')).toHaveTextContent('somente leitura')
    const operations = calls.filter((call) => call.url.pathname.startsWith('/api/v1/operations/'))
    expect(operations.length).toBeGreaterThan(0)
    expect(operations.every((call) => call.url.searchParams.get('unitId') === unit.id)).toBe(true)
  })

  it('caixa não abre a administração do catálogo', async () => {
    mockApi(CASHIER, () => json({ code: 'ACCESS_DENIED' }, 403))
    renderAt('/app/management/products')
    expect(await screen.findByText('Acesso indisponível')).toBeVisible()
    expect(calls.some((call) => call.url.pathname.startsWith('/api/v1/operations/'))).toBe(false)
  })

  it('revogação no servidor não mantém dados como atuais', async () => {
    mockApi(OWNER, (url) =>
      url.pathname.endsWith('/products')
        ? json({ code: 'ACCESS_DENIED' }, 403)
        : standardCatalog([])(url, {}),
    )
    renderAt('/app/management/products')
    expect(await screen.findByText('Acesso ao catálogo indisponível')).toBeVisible()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Tentar de novo' })).not.toBeInTheDocument()
  })

  it('identity indisponível mostra erro com nova tentativa', async () => {
    mockApi(OWNER, (url) =>
      url.pathname.endsWith('/products')
        ? json({ code: 'IDENTITY_UNAVAILABLE' }, 503)
        : standardCatalog([])(url, {}),
    )
    renderAt('/app/management/products', 'dark')
    expect(await screen.findByText('Catálogo indisponível')).toBeVisible()
    expect(screen.getByRole('button', { name: 'Tentar de novo' })).toBeVisible()
    expect(document.documentElement.dataset['theme']).toBe('dark')
  })
})

describe('Management · Categorias', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    window.localStorage.clear()
  })

  it('lista com contagem real e explica a categoria em uso', async () => {
    const user = userEvent.setup()
    mockApi(OWNER, standardCatalog([]))
    renderAt('/app/management/categories')
    expect(await screen.findByRole('heading', { level: 1, name: 'Categorias' })).toBeVisible()
    expect(await screen.findByRole('heading', { name: 'Grelhados' })).toBeVisible()
    expect(screen.getByRole('heading', { name: 'Grelhados' }).closest('article')).toHaveTextContent(
      '1 produto ativo',
    )
    await user.click(screen.getByRole('button', { name: 'Arquivar Grelhados' }))
    const dialog = await screen.findByRole('dialog', { name: 'Arquivar categoria' })
    expect(dialog).toHaveTextContent('Arquive ou mova esses produtos antes')
    await user.click(within(dialog).getByRole('button', { name: 'Entendi' }))
    expect(calls.some((call) => call.url.pathname.endsWith('/archive'))).toBe(false)
    expect(screen.getByRole('button', { name: 'Reativar Sazonais' })).toBeVisible()
  })

  it('cria categoria e mostra o conflito de nome vindo da API', async () => {
    const user = userEvent.setup()
    const base = standardCatalog([])
    mockApi(OWNER, (url, init) => {
      if (init.method === 'POST') return json({ code: 'CATEGORY_NAME_CONFLICT', status: 409 }, 409)
      return base(url, init)
    })
    renderAt('/app/management/categories')
    await user.click(await screen.findByRole('button', { name: 'Nova categoria' }))
    const dialog = await screen.findByRole('dialog', { name: 'Nova categoria' })
    await user.type(within(dialog).getByLabelText(/^Nome/), 'Grelhados')
    await user.click(within(dialog).getByRole('button', { name: 'Criar categoria' }))
    expect(await within(dialog).findByText('Já existe uma categoria com este nome.')).toBeVisible()
    const post = calls.find((call) => call.init.method === 'POST')!
    expect((post.init.headers as Record<string, string>)['Idempotency-Key']).toBeTruthy()
  })
})

describe('consulta remota do catálogo', () => {
  it('ignora respostas fora de ordem e não mostra dado de outro tenant', async () => {
    const pending: Array<(value: CatalogResult<string>) => void> = []
    const { result, rerender } = renderHook(
      ({ key }) => useRemote<string>(key, () => new Promise((resolve) => pending.push(resolve))),
      {
        initialProps: { key: 'org-a:-|products|1' as string | null },
      },
    )
    rerender({ key: 'org-a:-|products|2' })
    await act(async () => {
      pending[1]!({ ok: true, body: 'segunda' })
    })
    expect(result.current.state).toEqual({ status: 'ready', data: 'segunda' })
    await act(async () => {
      pending[0]!({ ok: true, body: 'primeira atrasada' })
    })
    expect(result.current.state).toEqual({ status: 'ready', data: 'segunda' })
    rerender({ key: 'org-b:-|products|1' })
    expect(result.current.state).toEqual({ status: 'loading', previous: null })
    rerender({ key: 'org-b:-|products|2' })
    await act(async () => {
      pending[3]!({ ok: true, body: 'b' })
    })
    rerender({ key: 'org-b:-|products|3' })
    expect(result.current.state).toEqual({ status: 'loading', previous: 'b' })
  })
})

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': status >= 400 ? 'application/problem+json' : 'application/json' },
  })
}
