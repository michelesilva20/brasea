import {
  createProduct,
  failureMessage,
  listProducts,
  updateProduct,
  type Product,
} from './catalog-api.ts'

const scope = { organizationId: '11111111-1111-4111-8111-111111111111', unitId: null }
const product: Product = {
  id: 'p1',
  organizationId: scope.organizationId,
  categoryId: 'c1',
  categoryName: 'Grelhados',
  name: 'Picanha',
  description: null,
  sku: 'PIC-1',
  basePrice: { amount: '89.90', currency: 'BRL' },
  status: 'ACTIVE',
  createdAt: '2026-12-01T10:00:00Z',
  updatedAt: '2026-12-01T10:00:00Z',
  version: 3,
}

function problem(status: number, code: string) {
  return new Response(JSON.stringify({ status, code, detail: `detalhe ${code}` }), {
    status,
    headers: { 'Content-Type': 'application/problem+json' },
  })
}

describe('cliente do catálogo', () => {
  afterEach(() => vi.unstubAllGlobals())

  it('envia contexto, filtros e ordenação controlada na listagem', async () => {
    const fetch = vi.fn(() =>
      Promise.resolve(
        new Response(
          JSON.stringify({ items: [], page: 0, size: 12, totalElements: 0, totalPages: 0 }),
        ),
      ),
    )
    vi.stubGlobal('fetch', fetch)
    await listProducts(
      { ...scope, unitId: '22222222-2222-4222-8222-222222222222' },
      {
        page: 2,
        size: 12,
        search: '  pic ',
        categoryId: 'c1',
        status: 'ARCHIVED',
        sort: 'basePrice,desc',
      },
    )
    const url = new URL(String((fetch.mock.calls[0] as unknown[])[0]), 'http://localhost')
    expect(url.pathname).toBe(`/api/v1/operations/organizations/${scope.organizationId}/products`)
    expect(Object.fromEntries(url.searchParams)).toEqual({
      page: '2',
      size: '12',
      status: 'ARCHIVED',
      sort: 'basePrice,desc',
      search: 'pic',
      categoryId: 'c1',
      unitId: '22222222-2222-4222-8222-222222222222',
    })
  })

  it('usa Idempotency-Key na criação e If-Match na edição, com CSRF', async () => {
    document.cookie = 'XSRF-TOKEN=csrf-123'
    const fetch = vi.fn(() =>
      Promise.resolve(
        new Response(JSON.stringify(product), {
          status: 201,
          headers: { 'Idempotent-Replayed': 'true' },
        }),
      ),
    )
    vi.stubGlobal('fetch', fetch)
    const created = await createProduct(
      scope,
      {
        name: 'Picanha',
        sku: 'PIC-1',
        categoryId: 'c1',
        description: null,
        basePrice: { amount: '89.90', currency: 'BRL' },
      },
      'brasea-0123456789abcdef',
    )
    expect(created.ok && created.replayed).toBe(true)
    const createHeaders = (fetch.mock.calls[0] as unknown[])[1] as RequestInit
    expect(createHeaders.headers).toMatchObject({
      'Idempotency-Key': 'brasea-0123456789abcdef',
      'X-XSRF-TOKEN': 'csrf-123',
    })
    await updateProduct(scope, product, { name: 'Picanha nobre' })
    const patch = (fetch.mock.calls[1] as unknown[])[1] as RequestInit
    expect(patch.method).toBe('PATCH')
    expect(patch.headers).toMatchObject({ 'If-Match': '"3"' })
    expect(JSON.parse(String(patch.body))).toEqual({ name: 'Picanha nobre' })
  })

  it('traduz 401, 403, 404, 409, 412, 428, 503 e 504', async () => {
    const cases: Array<[number, string, string]> = [
      [401, '', 'expired'],
      [403, 'ACCESS_DENIED', 'denied'],
      [404, 'PRODUCT_NOT_FOUND', 'not-found'],
      [409, 'PRODUCT_SKU_CONFLICT', 'conflict'],
      [412, 'VERSION_CONFLICT', 'version'],
      [428, 'VERSION_REQUIRED', 'version'],
      [503, 'IDENTITY_UNAVAILABLE', 'unavailable'],
      [504, 'AUTHORIZATION_TIMEOUT', 'unavailable'],
    ]
    for (const [status, code, kind] of cases) {
      vi.stubGlobal(
        'fetch',
        vi.fn(() => Promise.resolve(problem(status, code))),
      )
      const result = await listProducts(scope, {
        page: 0,
        size: 12,
        search: '',
        categoryId: '',
        status: 'ACTIVE',
        sort: 'name,asc',
      })
      expect(result.ok).toBe(false)
      if (!result.ok) {
        expect(result.failure.kind).toBe(kind)
        expect(failureMessage(result.failure)).not.toBe('')
      }
    }
  })

  it('não confunde cancelamento com falha de rede', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(() => Promise.reject(new DOMException('cancelado', 'AbortError'))),
    )
    const aborted = await listProducts(scope, {
      page: 0,
      size: 12,
      search: '',
      categoryId: '',
      status: 'ACTIVE',
      sort: 'name,asc',
    })
    expect(!aborted.ok && aborted.failure.kind).toBe('aborted')
    vi.stubGlobal(
      'fetch',
      vi.fn(() => Promise.reject(new TypeError('rede'))),
    )
    const offline = await listProducts(scope, {
      page: 0,
      size: 12,
      search: '',
      categoryId: '',
      status: 'ACTIVE',
      sort: 'name,asc',
    })
    expect(!offline.ok && offline.failure.kind).toBe('unavailable')
  })
})
