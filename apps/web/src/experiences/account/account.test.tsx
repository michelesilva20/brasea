import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { ThemeProvider } from '@brasea/ui'
import { routes } from '../../app/router/routes.tsx'

const profile = {
  id: '50a127bb-2477-4d43-a6a1-d6e9e5fbc634',
  displayName: 'Ana Costa',
  email: 'ana@localhost',
  emailVerified: false,
  status: 'ACTIVE',
  createdAt: '2026-11-30T12:00:00Z',
  updatedAt: '2026-11-30T12:00:00Z',
  version: 0,
}

function mockFetch(handler: (url: string, init?: RequestInit) => Response | Promise<Response>) {
  vi.stubGlobal(
    'fetch',
    vi.fn((input: RequestInfo | URL, init?: RequestInit) =>
      Promise.resolve(handler(String(input), init)),
    ),
  )
}

function renderAt(path: string) {
  const router = createMemoryRouter(routes, { initialEntries: [path] })
  render(
    <ThemeProvider defaultMode="light">
      <RouterProvider router={router} />
    </ThemeProvider>,
  )
}

beforeEach(() => {
  mockFetch((url) => {
    if (url.endsWith('/api/v1/auth/session')) {
      return json({ authenticated: true, subject: 'ana', displayName: 'Ana Costa' })
    }
    if (url.endsWith('/api/v1/identity/profiles/me')) {
      return json(profile, { ETag: '"0"' })
    }
    return json({}, { status: 500 })
  })
})

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('Minha conta', () => {
  it('mostra o perfil persistido e a ausência de organização', async () => {
    renderAt('/app/account')
    expect(await screen.findByRole('heading', { name: 'Minha conta' })).toBeVisible()
    expect(screen.getByText('Nenhuma organização disponível para este perfil.')).toBeVisible()
    expect(screen.getByText('E-mail não verificado')).toBeVisible()
    expect(screen.queryByText(/Forno 27/)).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Minha conta' })).toHaveAttribute(
      'href',
      '/app/account',
    )
  })

  it('pede criação quando o perfil não existe e não usa GET para gravar', async () => {
    const fetchSpy = vi.fn((input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input)
      if (url.endsWith('/api/v1/auth/session'))
        return Promise.resolve(json({ authenticated: true, subject: 'ana', displayName: 'Ana' }))
      if (init?.method === 'PUT')
        return Promise.resolve(json(profile, { status: 201, ETag: '"0"' }))
      return Promise.resolve(json({}, { status: 404 }))
    })
    vi.stubGlobal('fetch', fetchSpy)
    renderAt('/app/account')
    await userEvent.click(await screen.findByRole('button', { name: 'Criar meu perfil' }))
    expect(await screen.findByRole('heading', { name: 'Minha conta' })).toBeVisible()
    expect(
      fetchSpy.mock.calls.some(
        (call) => String(call[0]).includes('/profiles/me') && call[1]?.method === 'GET',
      ),
    ).toBe(true)
    expect(fetchSpy.mock.calls.filter((call) => call[1]?.method === 'PUT')).toHaveLength(1)
  })

  it('salva o nome e trata conflito de versão', async () => {
    const user = userEvent.setup()
    let conflict = false
    vi.stubGlobal(
      'fetch',
      vi.fn((input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input)
        if (url.endsWith('/api/v1/auth/session'))
          return Promise.resolve(
            json({ authenticated: true, subject: 'ana', displayName: 'Ana Costa' }),
          )
        if (init?.method === 'PATCH') {
          conflict = true
          return Promise.resolve(json({}, { status: 412 }))
        }
        return Promise.resolve(
          json(conflict ? { ...profile, displayName: 'Ana Lima', version: 1 } : profile, {
            ETag: conflict ? '"1"' : '"0"',
          }),
        )
      }),
    )
    renderAt('/app/account')
    await user.click(await screen.findByRole('button', { name: 'Editar nome' }))
    const field = screen.getByLabelText(/Nome de apresentação/)
    await user.clear(field)
    await user.type(field, 'Ana Lima')
    await user.click(screen.getByRole('button', { name: 'Salvar' }))
    expect(await screen.findByRole('status')).toHaveTextContent(/recarregados/)
  })
})

function json(body: unknown, init?: { status?: number; ETag?: string }) {
  return new Response(JSON.stringify(body), {
    status: init?.status ?? 200,
    headers: {
      'Content-Type': 'application/json',
      ...(init?.ETag ? { ETag: init.ETag } : {}),
    },
  })
}
