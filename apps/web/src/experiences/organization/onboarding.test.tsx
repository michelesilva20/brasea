import { render, screen, waitFor } from '@testing-library/react'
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

function renderAt(path: string) {
  render(
    <ThemeProvider defaultMode="light">
      <RouterProvider router={createMemoryRouter(routes, { initialEntries: [path] })} />
    </ThemeProvider>,
  )
}

describe('onboarding empresarial', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    window.localStorage.clear()
  })

  it('abre o onboarding quando não há organização e confirma uma única criação', async () => {
    const user = userEvent.setup()
    const keys: string[] = []
    let created = false
    vi.stubGlobal(
      'fetch',
      vi.fn((input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input)
        if (url.endsWith('/api/v1/auth/session')) {
          return Promise.resolve(
            json({ authenticated: true, subject: 'ana', displayName: 'Ana Costa' }),
          )
        }
        if (url.endsWith('/api/v1/identity/profiles/me')) return Promise.resolve(json(profile))
        if (url.endsWith('/api/v1/identity/organizations') && init?.method === 'POST') {
          keys.push(String(new Headers(init.headers).get('Idempotency-Key')))
          const body = String(init.body)
          expect(body).not.toContain('role')
          expect(body).not.toContain('ownerId')
          if (!created) return Promise.resolve(json({}, { status: 500 }))
          created = true
          return Promise.resolve(
            json(
              { organization, firstUnit: unit, membership: { role: 'OWNER', status: 'ACTIVE' } },
              { status: 201 },
            ),
          )
        }
        if (url.endsWith('/api/v1/identity/organizations')) {
          return Promise.resolve(json(created ? [organization] : []))
        }
        if (url.includes('/units')) return Promise.resolve(json(created ? [unit] : []))
        return Promise.resolve(json({}, { status: 500 }))
      }),
    )
    renderAt('/app/workspace')
    await user.click(await screen.findByRole('link', { name: 'Abrir onboarding' }))
    await user.type(await screen.findByLabelText(/Nome da empresa/), 'Casa Ana')
    await user.click(screen.getByRole('button', { name: 'Avançar' }))
    await user.click(screen.getByRole('button', { name: 'Café' }))
    await user.click(screen.getByRole('button', { name: 'Avançar' }))
    await user.type(screen.getByLabelText(/Nome da unidade/), 'Unidade Centro')
    await user.click(screen.getByRole('button', { name: 'Avançar' }))
    expect(screen.getByText(/será vinculada como proprietária/)).toBeVisible()
    await user.click(screen.getByRole('button', { name: 'Confirmar' }))
    expect(await screen.findByRole('alert')).toBeVisible()
    created = true
    await user.click(screen.getByRole('button', { name: 'Confirmar' }))
    expect(await screen.findByRole('heading', { name: 'Sessão iniciada.' })).toBeVisible()
    expect(keys[0]).toBe(keys[1])
    expect(screen.getAllByText(/Casa Ana/).length).toBeGreaterThan(0)
    expect(screen.queryByText(/Forno 27/)).not.toBeInTheDocument()
  })

  it('troca a organização e descarta a unidade incompatível', async () => {
    const second = {
      ...organization,
      id: '33333333-3333-4333-8333-333333333333',
      displayName: 'Casa Bia',
    }
    const secondUnit = {
      ...unit,
      id: '44444444-4444-4444-8444-444444444444',
      organizationId: second.id,
      displayName: 'Unidade Bia',
    }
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
        if (url.endsWith('/organizations')) return Promise.resolve(json([organization, second]))
        if (url.includes(second.id)) return Promise.resolve(json([secondUnit]))
        if (url.includes('/units')) return Promise.resolve(json([unit]))
        return Promise.resolve(json({}, { status: 500 }))
      }),
    )
    renderAt('/app/workspace')
    expect(await screen.findByLabelText('Organização')).toHaveValue(organization.id)
    await waitFor(() => expect(screen.getByLabelText('Unidade')).toHaveValue(unit.id))
    await userEvent.selectOptions(screen.getByLabelText('Organização'), second.id)
    expect(await screen.findByLabelText('Unidade')).toHaveValue(secondUnit.id)
    expect(screen.queryByRole('option', { name: 'Unidade Centro' })).not.toBeInTheDocument()
  })
})

function json(body: unknown, init?: { status?: number }) {
  return new Response(JSON.stringify(body), {
    status: init?.status ?? 200,
    headers: { 'Content-Type': 'application/json' },
  })
}
