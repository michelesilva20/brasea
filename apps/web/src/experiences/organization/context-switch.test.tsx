import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { ThemeProvider } from '@brasea/ui'
import { routes } from '../../app/router/routes.tsx'

const first = {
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

const second = { ...first, id: '33333333-3333-4333-8333-333333333333', displayName: 'Casa Bia' }

const firstUnit = {
  id: '22222222-2222-4222-8222-222222222222',
  organizationId: first.id,
  displayName: 'Unidade Centro',
  city: 'Campinas',
  timeZone: 'America/Sao_Paulo',
  status: 'ACTIVE',
  createdAt: first.createdAt,
  updatedAt: first.updatedAt,
  version: 0,
}

const secondUnit = {
  ...firstUnit,
  id: '44444444-4444-4444-8444-444444444444',
  organizationId: second.id,
  displayName: 'Unidade Bia',
}

function context(organizationId: string, unitId: string, permissions: string[]) {
  return {
    profileId: '50a127bb-2477-4d43-a6a1-d6e9e5fbc634',
    organizationId,
    unitId,
    role: permissions.includes('organization.update') ? 'OWNER' : 'MANAGER',
    scope: permissions.includes('organization.update') ? 'ORGANIZATION' : 'UNIT',
    catalogVersion: '2026.11.30',
    permissions,
    unitIds: [unitId],
  }
}

describe('troca de contexto', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    window.localStorage.clear()
  })

  it('descarta uma resposta antiga que chega depois da troca de organização', async () => {
    const late: Array<(response: Response) => void> = []
    vi.stubGlobal(
      'fetch',
      vi.fn((input: RequestInfo | URL) => {
        const url = String(input)
        if (url.endsWith('/api/v1/auth/session')) {
          return Promise.resolve(
            json({ authenticated: true, subject: 'ana', displayName: 'Ana Costa' }),
          )
        }
        if (url.endsWith('/profiles/me')) {
          return Promise.resolve(
            json({
              id: '50a127bb-2477-4d43-a6a1-d6e9e5fbc634',
              displayName: 'Ana Costa',
              email: 'ana@localhost',
              emailVerified: true,
              status: 'ACTIVE',
              createdAt: first.createdAt,
              updatedAt: first.updatedAt,
              version: 0,
            }),
          )
        }
        if (url.endsWith('/organizations')) return Promise.resolve(json([first, second]))
        if (url.endsWith('/context') && url.includes(first.id)) {
          return new Promise<Response>((resolve) => late.push(resolve))
        }
        if (url.endsWith('/context') && url.includes(second.id)) {
          return Promise.resolve(
            json(context(second.id, secondUnit.id, ['unit.read', 'context.read'])),
          )
        }
        if (url.includes(second.id)) return Promise.resolve(json([secondUnit]))
        if (url.includes('/units')) return Promise.resolve(json([firstUnit]))
        return Promise.resolve(json({}, { status: 404 }))
      }),
    )
    render(
      <ThemeProvider defaultMode="light">
        <RouterProvider
          router={createMemoryRouter(routes, { initialEntries: ['/app/workspace'] })}
        />
      </ThemeProvider>,
    )
    expect(await screen.findByLabelText('Organização')).toHaveValue(first.id)
    await userEvent.selectOptions(screen.getByLabelText('Organização'), second.id)
    expect(await screen.findByRole('option', { name: 'Unidade Bia' })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Empresa' })).not.toBeInTheDocument()
    late.forEach((resolve) =>
      resolve(json(context(first.id, firstUnit.id, ['organization.update', 'membership.read']))),
    )
    await screen.findByLabelText('Organização')
    expect(screen.getByLabelText('Organização')).toHaveValue(second.id)
    expect(screen.queryByRole('link', { name: 'Empresa' })).not.toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Equipe' })).not.toBeInTheDocument()
    expect(window.localStorage.getItem('brasea.unit')).toBe(secondUnit.id)
  })
})

function json(body: unknown, init?: { status?: number }) {
  return new Response(JSON.stringify(body), {
    status: init?.status ?? 200,
    headers: { 'Content-Type': 'application/json' },
  })
}
