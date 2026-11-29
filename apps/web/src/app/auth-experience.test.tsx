import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { ThemeProvider } from '@brasea/ui'
import { routes } from './router/routes.tsx'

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
  fetchSpy = vi.fn()
  vi.stubGlobal('fetch', fetchSpy)
  xhrOpen = vi.spyOn(XMLHttpRequest.prototype, 'open')
  beacon = vi.fn()
  Object.defineProperty(navigator, 'sendBeacon', { value: beacon, configurable: true })
})

afterEach(() => {
  vi.unstubAllGlobals()
})

const noNetwork = () => {
  expect(fetchSpy).not.toHaveBeenCalled()
  expect(xhrOpen).not.toHaveBeenCalled()
  expect(beacon).not.toHaveBeenCalled()
}

describe('rotas', () => {
  it('redireciona / para /login', async () => {
    const router = renderAt('/')
    expect(
      await screen.findByRole('heading', { level: 1, name: 'Bom ter você aqui.' }),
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
  it('exibe o conteúdo oficial do painel editorial e do formulário', async () => {
    renderAt('/login')
    expect(await screen.findByText('Bom ter você aqui.')).toBeInTheDocument()
    expect(screen.getByText('Entre no seu espaço de trabalho.')).toBeInTheDocument()
    expect(screen.getByText('BRASEA / Acesso')).toBeInTheDocument()
    expect(screen.getByText('The Food Service OS')).toBeInTheDocument()
    expect(screen.getByText('The Art of Operating')).toBeInTheDocument()
    expect(screen.getByText(/Por trás de cada/)).toBeInTheDocument()
    expect(screen.getByText('Seu espaço de trabalho BRASEA.')).toBeInTheDocument()
    expect(screen.getByPlaceholderText('voce@empresa.com')).toBeInTheDocument()
    expect(screen.getByPlaceholderText('Sua senha')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Acessar meu espaço' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Esqueci minha senha' })).toHaveAttribute(
      'href',
      '/forgot-password',
    )
  })

  it('valida campos vazios, mostra mensagens e não envia nada', async () => {
    renderAt('/login')
    await userEvent.click(await screen.findByRole('button', { name: 'Acessar meu espaço' }))
    expect(await screen.findByText('Informe seu e-mail')).toBeInTheDocument()
    expect(screen.getByText('Informe sua senha')).toBeInTheDocument()
    noNetwork()
  })

  it('valida e-mail inválido', async () => {
    renderAt('/login')
    await userEvent.type(await screen.findByLabelText(/E-mail profissional/), 'invalido')
    await userEvent.type(screen.getByLabelText(/Senha/), 'x')
    await userEvent.click(screen.getByRole('button', { name: 'Acessar meu espaço' }))
    expect(await screen.findByText('Informe um e-mail válido')).toBeInTheDocument()
  })

  it('mostra processamento e depois indisponibilidade, sem enviar, persistir ou manter a senha', async () => {
    renderAt('/login')
    await userEvent.type(await screen.findByLabelText(/E-mail profissional/), 'chef@empresa.com')
    await userEvent.type(screen.getByLabelText(/Senha/), 'senha-de-teste')
    const submit = screen.getByRole('button', { name: 'Acessar meu espaço' })
    await userEvent.click(submit)
    expect(submit).toHaveAttribute('aria-busy', 'true')

    const alert = await screen.findByText('Integração de acesso em preparação', undefined, {
      timeout: 3000,
    })
    expect(alert).toBeInTheDocument()
    expect(screen.getByText(/Nenhuma credencial foi enviada/)).toBeInTheDocument()

    expect(screen.getByLabelText(/Senha/)).toHaveValue('')
    noNetwork()
    expect(window.localStorage.getItem('brasea.session')).toBeNull()
    const stored = JSON.stringify({ ...window.localStorage })
    expect(stored).not.toContain('senha-de-teste')
    expect(stored).not.toContain('chef@empresa.com')
    expect(window.sessionStorage.length).toBe(0)
    expect(document.cookie).toBe('')
  })

  it('alterna a visibilidade da senha', async () => {
    renderAt('/login')
    const password = await screen.findByLabelText(/Senha/)
    expect(password).toHaveAttribute('type', 'password')
    await userEvent.click(screen.getByRole('button', { name: 'Mostrar senha' }))
    expect(password).toHaveAttribute('type', 'text')
  })

  it('permite alternar o tema pelo toggle', async () => {
    renderAt('/login')
    await userEvent.click(await screen.findByTestId('theme-toggle'))
    expect(document.documentElement.dataset['theme']).toBe('dark')
  })

  it('o painel editorial permite pausar e retomar a animação', async () => {
    renderAt('/login')
    const aside = await screen.findByRole('complementary', { name: 'Apresentação da BRASEA' })
    const pause = within(aside).getByRole('button', { name: /Pausar animação/ })
    expect(aside).toHaveAttribute('data-motion', 'running')
    await userEvent.click(pause)
    expect(aside).toHaveAttribute('data-motion', 'paused')
    expect(within(aside).getByRole('button', { name: /Retomar animação/ })).toHaveAttribute(
      'aria-pressed',
      'true',
    )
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
    expect(screen.getByText('Informe o e-mail vinculado à sua conta BRASEA.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Recuperar acesso' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Voltar ao login' })).toHaveAttribute('href', '/login')
  })

  it('valida o e-mail', async () => {
    renderAt('/forgot-password')
    await userEvent.click(await screen.findByRole('button', { name: 'Recuperar acesso' }))
    expect(await screen.findByText('Informe seu e-mail')).toBeInTheDocument()
    await userEvent.type(screen.getByLabelText(/E-mail profissional/), 'x')
    await userEvent.click(screen.getByRole('button', { name: 'Recuperar acesso' }))
    expect(await screen.findByText('Informe um e-mail válido')).toBeInTheDocument()
  })

  it('nunca simula envio: informa indisponibilidade e não faz requisições', async () => {
    renderAt('/forgot-password')
    await userEvent.type(await screen.findByLabelText(/E-mail profissional/), 'chef@empresa.com')
    await userEvent.click(screen.getByRole('button', { name: 'Recuperar acesso' }))
    expect(
      await screen.findByText('Recuperação indisponível no momento', undefined, { timeout: 3000 }),
    ).toBeInTheDocument()
    expect(screen.getByText(/Nenhum e-mail foi enviado/)).toBeInTheDocument()
    expect(screen.queryByText(/enviamos|enviado com sucesso/i)).not.toBeInTheDocument()
    noNetwork()
  })
})
