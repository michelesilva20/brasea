import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { ThemeProvider } from '@brasea/ui'
import { preloadAccessExperience, routes } from './router/routes.tsx'

function renderAt(path: string) {
  const router = createMemoryRouter(routes, { initialEntries: [path] })
  render(
    <ThemeProvider defaultMode="light">
      <RouterProvider router={router} />
    </ThemeProvider>,
  )
  return router
}

let fetchSpy: ReturnType<typeof vi.fn>
let xhrOpen: ReturnType<typeof vi.spyOn>
let beacon: ReturnType<typeof vi.fn>

beforeEach(() => {
  fetchSpy = vi.fn().mockResolvedValue({
    ok: true,
    status: 200,
    json: async () => ({ authenticated: false }),
  })
  vi.stubGlobal('fetch', fetchSpy)
  xhrOpen = vi.spyOn(XMLHttpRequest.prototype, 'open')
  beacon = vi.fn()
  Object.defineProperty(navigator, 'sendBeacon', { value: beacon, configurable: true })
})

afterEach(() => {
  vi.unstubAllGlobals()
})

const noCredentialNetwork = () => {
  for (const call of fetchSpy.mock.calls) {
    expect(String(call[0])).toBe('/api/v1/auth/session')
    const init = call[1] as RequestInit | undefined
    expect(init?.body ?? null).toBeNull()
  }
  expect(xhrOpen).not.toHaveBeenCalled()
  expect(beacon).not.toHaveBeenCalled()
}

beforeAll(async () => {
  await preloadAccessExperience()
})

describe('rotas', () => {
  it('redireciona / para /login', async () => {
    const router = renderAt('/')
    expect(
      await screen.findByRole('heading', { level: 1, name: 'Bem-vindo à sua operação.' }),
    ).toBeVisible()
    expect(router.state.location.pathname).toBe('/login')
  })

  it('exibe 404 simples em rota inexistente', async () => {
    renderAt('/nao-existe')
    expect(await screen.findByRole('heading', { level: 1 })).toBeInTheDocument()
    expect(screen.queryByTestId('login-form')).not.toBeInTheDocument()
  })
})

describe('Login', () => {
  it('exibe o conteúdo oficial do formulário e remove a composição rejeitada', async () => {
    renderAt('/login')
    expect(await screen.findByText('Bem-vindo à sua operação.')).toBeInTheDocument()
    expect(screen.getByText('Acesse sua conta BRASEA para continuar.')).toBeInTheDocument()
    expect(screen.getByText('BRASEA / Acesso')).toBeInTheDocument()
    expect(screen.queryByText('The Food Service OS')).not.toBeInTheDocument()
    expect(screen.queryByText(/The Art of Operating/i)).not.toBeInTheDocument()
    expect(screen.queryByText(/Por trás de cada/)).not.toBeInTheDocument()
    expect(screen.getByText('A product by EMILABS.')).toBeInTheDocument()
    expect(screen.queryByLabelText(/Senha/)).not.toBeInTheDocument()
    expect(screen.queryByLabelText(/E-mail profissional/)).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Entrar na BRASEA' })).toHaveAttribute(
      'href',
      '/oauth2/authorization/keycloak',
    )
    expect(screen.getByRole('link', { name: 'Esqueci minha senha' })).toHaveAttribute(
      'href',
      '/forgot-password',
    )
    noCredentialNetwork()
  })

  it('não grava token nem credencial no navegador', async () => {
    renderAt('/login')
    await screen.findByRole('link', { name: 'Entrar na BRASEA' })
    expect(window.localStorage.length).toBe(0)
    expect(window.sessionStorage.length).toBe(0)
    expect(document.cookie).toBe('')
  })

  it('permite alternar o tema pelo toggle', async () => {
    renderAt('/login')
    await userEvent.click(await screen.findByTestId('theme-toggle'))
    expect(document.documentElement.dataset['theme']).toBe('dark')
  })

  it('compõe fotografia e Signature Petal decorativas, com uma única marca no formulário', async () => {
    renderAt('/login')
    await screen.findByRole('heading', { level: 1, name: 'Bem-vindo à sua operação.' })
    // Sem painel editorial nem controle de pausa.
    expect(screen.queryByRole('complementary')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Pausar|Retomar/ })).not.toBeInTheDocument()
    // Logo oficial único (tema claro: principal).
    const logos = screen.getAllByRole('img', { name: 'BRASEA' })
    expect(logos).toHaveLength(1)
    expect(logos[0]).toHaveAttribute('src', expect.stringMatching(/brasea-logo-principal\.svg$/))
    // Fotografia e geometria decorativas, ocultas de tecnologias assistivas.
    const photo = screen.getByTestId('gastronomic-image')
    expect(photo).toHaveAttribute('aria-hidden', 'true')
    expect(['image', 'placeholder']).toContain(photo.getAttribute('data-photo-state'))
    expect(screen.getByTestId('signature-petal')).toHaveAttribute('aria-hidden', 'true')
    expect(screen.getByTestId('auth-backdrop-shape')).toHaveAttribute('aria-hidden', 'true')
    // A assinatura continua sendo uma pétala; o Bloom de quatro pétalas não é usado.
    expect(screen.getByTestId('signature-petal').querySelectorAll('path')).toHaveLength(1)
  })

  it('preserva a composição visual ao navegar para a recuperação', async () => {
    renderAt('/login')
    const artwork = await screen.findByTestId('authentication-artwork')
    await userEvent.click(await screen.findByRole('link', { name: 'Esqueci minha senha' }))
    await screen.findByRole('heading', { level: 1, name: 'Recupere seu acesso.' })
    expect(screen.getByTestId('authentication-artwork')).toBe(artwork)
  })
  it('o link "Esqueci minha senha" leva à recuperação', async () => {
    const router = renderAt('/login')
    await userEvent.click(await screen.findByRole('link', { name: 'Esqueci minha senha' }))
    expect(
      await screen.findByRole('heading', { level: 1, name: 'Recupere seu acesso.' }),
    ).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/forgot-password')
  })
})

describe('Recuperação de acesso', () => {
  it('exibe o conteúdo oficial', async () => {
    renderAt('/forgot-password')
    expect(
      await screen.findByRole('heading', { level: 1, name: 'Recupere seu acesso.' }),
    ).toBeInTheDocument()
    expect(
      screen.getByText('A recuperação continua na página segura da BRASEA.'),
    ).toBeInTheDocument()
    expect(screen.queryByLabelText(/E-mail profissional/)).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Continuar com segurança' })).toHaveAttribute(
      'href',
      '/oauth2/authorization/keycloak',
    )
    expect(screen.getByRole('link', { name: 'Voltar ao login' })).toHaveAttribute('href', '/login')
    expect(screen.queryByText(/enviado com sucesso/i)).not.toBeInTheDocument()
  })
})

describe('sessão', () => {
  it('protege a área autenticada e não apresenta organização fictícia', async () => {
    renderAt('/app/workspace')
    expect(
      await screen.findByRole('heading', { level: 1, name: 'Bem-vindo à sua operação.' }),
    ).toBeVisible()
    expect(screen.queryByText(/Forno 27/)).not.toBeInTheDocument()
  })

  it('mostra o contexto empresarial indisponível quando há sessão', async () => {
    fetchSpy.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({
        authenticated: true,
        subject: 'subject-dev',
        displayName: 'Usuário de desenvolvimento',
      }),
    })
    renderAt('/app/workspace')
    expect(
      await screen.findByRole('heading', { level: 1, name: 'Olá, Usuário de desenvolvimento.' }),
    ).toBeVisible()
    expect(screen.getByText('Usuário de desenvolvimento')).toBeInTheDocument()
    expect(screen.getByText(/contexto empresarial ainda não está disponível/)).toBeInTheDocument()
    expect(screen.queryByText(/Forno 27/)).not.toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: /Menu do perfil/ }))
    expect(screen.getByRole('button', { name: 'Sair' })).toBeInTheDocument()
  })

  it('informa indisponibilidade quando o gateway não responde', async () => {
    fetchSpy.mockRejectedValue(new Error('offline'))
    renderAt('/app/workspace')
    expect(
      await screen.findByRole('heading', {
        level: 1,
        name: 'Não foi possível consultar a sessão.',
      }),
    ).toBeVisible()
  })
})
