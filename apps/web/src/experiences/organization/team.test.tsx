import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { ThemeProvider } from '@brasea/ui'
import { routes } from '../../app/router/routes.tsx'

const organization = {
  id: '11111111-1111-4111-8111-111111111111',
  displayName: 'Casa Ana',
  businessType: 'CAFE',
  status: 'ACTIVE',
  countryCode: 'BR',
  defaultCurrency: 'BRL',
  createdAt: '2026-11-30T12:00:00Z',
  updatedAt: '2026-11-30T12:00:00Z',
  version: 0,
}

const unit = {
  id: '22222222-2222-4222-8222-222222222222',
  organizationId: organization.id,
  displayName: 'Unidade Centro',
  city: 'Campinas',
  timeZone: 'America/Sao_Paulo',
  status: 'ACTIVE',
  createdAt: '2026-11-30T12:00:00Z',
  updatedAt: '2026-11-30T12:00:00Z',
  version: 0,
}

const cashier = {
  profileId: '50a127bb-2477-4d43-a6a1-d6e9e5fbc634',
  organizationId: organization.id,
  unitId: unit.id,
  role: 'CASHIER',
  scope: 'UNIT',
  catalogVersion: '2026.11.30',
  permissions: ['unit.read', 'context.read', 'pos.access'],
  unitIds: [unit.id],
}

const ownerContext = {
  ...cashier,
  role: 'OWNER',
  scope: 'ORGANIZATION',
  permissions: [
    'organization.update',
    'membership.read',
    'membership.update',
    'membership.suspend',
    'context.read',
    'unit.create',
  ],
}

const member = {
  id: '55555555-5555-4555-8555-555555555555',
  organizationId: organization.id,
  profileId: '66666666-6666-4666-8666-666666666666',
  displayName: 'Caixa Centro',
  role: 'CASHIER',
  status: 'ACTIVE',
  scope: 'UNIT',
  unitIds: [unit.id],
  version: 0,
}

function renderAt(path: string) {
  render(
    <ThemeProvider defaultMode="light">
      <RouterProvider router={createMemoryRouter(routes, { initialEntries: [path] })} />
    </ThemeProvider>,
  )
}

function session(context: unknown, members: unknown[] = []) {
  vi.stubGlobal(
    'fetch',
    vi.fn((input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input)
      if (url.endsWith('/api/v1/auth/session')) {
        return Promise.resolve(
          json({ authenticated: true, subject: 'ana', displayName: 'Ana Costa' }),
        )
      }
      if (url.endsWith('/profiles/me')) {
        return Promise.resolve(
          json({
            id: cashier.profileId,
            displayName: 'Ana Costa',
            email: 'ana@localhost',
            emailVerified: true,
            status: 'ACTIVE',
            createdAt: organization.createdAt,
            updatedAt: organization.updatedAt,
            version: 0,
          }),
        )
      }
      if (url.endsWith('/organizations')) return Promise.resolve(json([organization]))
      if (url.includes('/members/') && init?.method === 'PATCH') {
        const headers = new Headers(init.headers)
        expect(headers.get('If-Match')).toBe('"0"')
        expect(String(init.body)).not.toContain('OWNER')
        return Promise.resolve(json({ ...member, status: 'SUSPENDED', version: 1 }))
      }
      if (url.endsWith('/members')) return Promise.resolve(json(members))
      if (url.endsWith('/context')) return Promise.resolve(json(context))
      if (url.includes('/units')) return Promise.resolve(json([unit]))
      return Promise.resolve(json({}, { status: 404 }))
    }),
  )
}

describe('equipe e acessos', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    window.localStorage.clear()
  })

  it('recusa a rota direta sem a permissão de leitura', async () => {
    session(cashier)
    renderAt('/app/settings/team')
    expect(await screen.findByRole('heading', { name: 'Acesso indisponível' })).toBeVisible()
    expect(screen.queryByRole('link', { name: 'Equipe' })).not.toBeInTheDocument()
  })

  it('suspende um vínculo subordinado com a versão atual', async () => {
    const user = userEvent.setup()
    session(ownerContext, [member])
    renderAt('/app/settings/team')
    expect(await screen.findByRole('heading', { name: 'Equipe e acessos' })).toBeVisible()
    expect(await screen.findByText('Caixa Centro')).toBeVisible()
    await user.click(screen.getByRole('button', { name: 'Suspender' }))
    const dialog = await screen.findByRole('dialog', { name: 'Suspender vínculo' })
    await user.click(within(dialog).getByRole('button', { name: 'Suspender' }))
    expect(await screen.findByRole('button', { name: 'Reativar' })).toBeVisible()
  })
})

function json(body: unknown, init?: { status?: number }) {
  return new Response(JSON.stringify(body), {
    status: init?.status ?? 200,
    headers: { 'Content-Type': 'application/json' },
  })
}
