import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { ThemeProvider } from '@brasea/ui'
import { routes } from '../../app/router/routes.tsx'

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

const ownerPermissions = [
  'organization.update',
  'unit.create',
  'membership.read',
  'management.access',
  'pos.access',
  'kitchen.access',
  'bloom.access',
]

function renderAt(path = '/app/workspace') {
  render(
    <ThemeProvider defaultMode="light">
      <RouterProvider router={createMemoryRouter(routes, { initialEntries: [path] })} />
    </ThemeProvider>,
  )
}

function mockApi(permissions: string[], organizations = [organization], units = [unit]) {
  vi.stubGlobal(
    'fetch',
    vi.fn((input: RequestInfo | URL) => {
      const url = String(input)
      if (url.endsWith('/api/v1/auth/session')) {
        return Promise.resolve(
          json({ authenticated: true, subject: 'ana', displayName: 'Ana Costa' }),
        )
      }
      if (url.endsWith('/profiles/me')) return Promise.resolve(json(profile))
      if (url.endsWith('/organizations')) return Promise.resolve(json(organizations))
      if (url.includes('/context')) {
        return Promise.resolve(
          json({
            profileId: profile.id,
            organizationId: organization.id,
            unitId: units[0]?.id ?? null,
            role: permissions.includes('organization.update')
              ? 'OWNER'
              : permissions.includes('management.access')
                ? 'MANAGER'
                : permissions.includes('kitchen.access')
                  ? 'KITCHEN'
                  : 'CASHIER',
            scope: permissions.includes('organization.update') ? 'ORGANIZATION' : 'UNIT',
            catalogVersion: '2026.11.30',
            permissions,
            unitIds: units.map((item) => item.id),
          }),
        )
      }
      if (url.includes('/units')) return Promise.resolve(json(units))
      return Promise.resolve(json({}, { status: 404 }))
    }),
  )
}

describe('workspace autenticado', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    window.localStorage.clear()
  })

  it('mostra ao proprietário as experiências previstas e os destinos reais', async () => {
    mockApi(ownerPermissions)
    renderAt()
    expect(await screen.findByRole('heading', { name: 'Management' })).toBeVisible()
    expect(screen.getByRole('heading', { name: 'Olá, Ana Costa.' })).toBeVisible()
    for (const status of screen.getAllByText('Ainda não disponível')) {
      expect(status.closest('a')).toBeNull()
    }
    expect(
      screen.getAllByRole('link', { name: /Equipe e acessos/ }).some((link) => {
        return link.getAttribute('href') === '/app/settings/team'
      }),
    ).toBe(true)
    expect(screen.queryByText(/Forno 27/)).not.toBeInTheDocument()
    expect(document.querySelector('.brasea-rise-in')).toBeTruthy()
  })

  it('usa a casca aprovada com destinos do vínculo real, sem dados de exemplo', async () => {
    mockApi([...ownerPermissions, 'catalog.read', 'ingredients.read', 'inventory.read'])
    renderAt()
    const nav = await screen.findByRole('navigation', { name: 'Navegação principal' })
    for (const label of [
      'Catálogo',
      'Ingredientes',
      'Estoque',
      'Empresa',
      'Unidades',
      'Equipe',
      'Minha conta',
    ]) {
      expect(await within(nav).findByRole('link', { name: label })).toBeVisible()
    }
    expect(within(nav).getByRole('link', { name: 'Visão geral' })).toHaveAttribute(
      'aria-current',
      'page',
    )
    expect(within(nav).getByRole('link', { name: 'Catálogo' })).toHaveAttribute(
      'href',
      '/app/management/products',
    )
    expect(await screen.findByLabelText('Organização')).toHaveValue(organization.id)
    expect(screen.getByLabelText('Unidade')).toHaveValue(unit.id)
    expect(screen.queryByText(/Helena/)).not.toBeInTheDocument()
    expect(screen.queryByText(/dados de exemplo/)).not.toBeInTheDocument()
  })

  it('omite a gestão empresarial para o caixa', async () => {
    mockApi(['unit.read', 'context.read', 'pos.access'])
    renderAt()
    expect(await screen.findByRole('heading', { name: 'POS' })).toBeVisible()
    expect(screen.queryByRole('link', { name: /Equipe e acessos/ })).not.toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Empresa' })).not.toBeInTheDocument()
    expect(screen.getAllByRole('link', { name: /Minha conta/ }).length).toBeGreaterThan(0)
  })

  it('oferece onboarding quando não há organização gravada', async () => {
    mockApi(ownerPermissions, [], [])
    renderAt()
    expect(await screen.findByRole('link', { name: 'Abrir onboarding' })).toBeVisible()
    expect(screen.queryByRole('heading', { name: 'Management' })).not.toBeInTheDocument()
  })

  it('trata membership ausente da lista como acesso revogado', async () => {
    window.localStorage.setItem('brasea.organization', organization.id)
    mockApi(ownerPermissions, [], [])
    renderAt()
    expect(await screen.findByText('Acesso indisponível')).toBeVisible()
    expect(screen.queryByRole('link', { name: 'Abrir onboarding' })).not.toBeInTheDocument()
  })

  it('abre a busca autorizada e não navega para o módulo inexistente', async () => {
    const user = userEvent.setup()
    mockApi(['unit.read', 'context.read', 'pos.access'])
    renderAt()
    expect(await screen.findByRole('heading', { name: 'POS' })).toBeVisible()
    await user.click(screen.getByRole('button', { name: /Abrir busca/ }))
    const dialog = await screen.findByRole('dialog', { name: 'Buscar na BRASEA' })
    expect(dialog).toHaveTextContent('Ainda não disponível')
    await user.click(screen.getByRole('option', { name: /POS/ }))
    expect(screen.getByRole('dialog', { name: 'Buscar na BRASEA' })).toBeVisible()
    await user.keyboard('{Escape}')
    await user.click(screen.getByRole('button', { name: /Menu do perfil/ }))
    const switcher = await screen.findByRole('region', { name: 'Experiências' })
    expect(switcher).toHaveTextContent('Ainda não disponível')
    expect(within(switcher).queryByRole('button', { name: 'Abrir' })).not.toBeInTheDocument()
  })

  it('restaura só o destino que continua autorizado', async () => {
    window.localStorage.setItem('brasea.workspace.destination', 'team')
    mockApi(ownerPermissions)
    renderAt()
    expect(await screen.findByRole('heading', { name: 'Continuar' })).toBeVisible()
  })

  it('descarta a continuidade quando o caixa não pode abrir a equipe', async () => {
    window.localStorage.setItem('brasea.workspace.destination', 'team')
    mockApi(['unit.read', 'context.read', 'pos.access'])
    renderAt()
    expect(await screen.findByRole('heading', { name: 'POS' })).toBeVisible()
    await waitFor(() =>
      expect(window.localStorage.getItem('brasea.workspace.destination')).toBeNull(),
    )
    expect(screen.queryByRole('heading', { name: 'Continuar' })).not.toBeInTheDocument()
  })

  it('mantém o hero no tema escuro', async () => {
    mockApi(ownerPermissions)
    render(
      <ThemeProvider defaultMode="dark">
        <RouterProvider
          router={createMemoryRouter(routes, { initialEntries: ['/app/workspace'] })}
        />
      </ThemeProvider>,
    )
    expect(await screen.findByRole('heading', { name: 'Olá, Ana Costa.' })).toBeVisible()
    expect(document.documentElement.dataset['theme']).toBe('dark')
  })
})

function json(body: unknown, init?: { status?: number }) {
  return new Response(JSON.stringify(body), {
    status: init?.status ?? 200,
    headers: { 'Content-Type': 'application/json' },
  })
}
