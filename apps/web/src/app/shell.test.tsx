import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { ThemeProvider } from '@brasea/ui'
import { OrganizationProvider } from '../shared/context/OrganizationProvider.tsx'
import { filterNavigation } from '../shared/navigation/registry.ts'
import { SIDEBAR_STORAGE_KEY } from '../shared/hooks/useSidebarPreference.ts'
import { OrganizationSwitcher } from '../experiences/workspace/components/OrganizationSwitcher.tsx'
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

beforeEach(() => {
  window.localStorage.clear()
  vi.stubGlobal(
    'fetch',
    vi.fn().mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ authenticated: false }),
    }),
  )
})

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('registro de navegação', () => {
  it('filtra destinos locais e não inventa resultado de negócio', () => {
    expect(filterNavigation('estoque').map((item) => item.id)).toEqual(['inventory'])
    expect(filterNavigation('muçarela')).toEqual([])
    expect(filterNavigation('   ')).toHaveLength(12)
  })
})

beforeAll(async () => {
  await import('../experiences/workspace/pages/OverviewPage.tsx')
})

describe('application shell', () => {
  it('mostra a visão geral aprovada e a rota ativa', async () => {
    renderAt('/preview/workspace')
    expect(
      await screen.findByRole('heading', { name: 'Olá, Helena.' }, { timeout: 15_000 }),
    ).toBeVisible()
    const sidebar = screen.getByRole('complementary', { name: 'Navegação da plataforma' })
    expect(within(sidebar).getByRole('link', { name: 'Visão geral' })).toHaveAttribute(
      'aria-current',
      'page',
    )
    expect(screen.getByRole('link', { name: 'Ir para o conteúdo' })).toBeInTheDocument()
  }, 20_000)

  it('mantém /preview/workspace e abre o aviso dos módulos', async () => {
    const user = userEvent.setup()
    const router = renderAt('/preview')
    expect(await screen.findByRole('heading', { name: 'Olá, Helena.' })).toBeVisible()
    expect(router.state.location.pathname).toBe('/preview/workspace')

    const sidebar = screen.getByRole('complementary', { name: 'Navegação da plataforma' })
    await user.click(within(sidebar).getByRole('link', { name: 'Produtos' }))
    expect(await screen.findByRole('heading', { name: 'Produtos' })).toBeVisible()
    expect(screen.getByText('Módulo indisponível')).toBeVisible()
    expect(screen.queryByText(/novo produto/i)).not.toBeInTheDocument()
    const trail = screen.getByRole('navigation', { name: 'Trilha' })
    expect(trail).toHaveTextContent('Gestão')
    expect(within(trail).getByRole('link', { name: 'Gestão' })).toHaveAttribute(
      'href',
      '/preview/management',
    )
    expect(within(sidebar).getByRole('link', { name: 'Produtos' })).toHaveAttribute(
      'aria-current',
      'page',
    )
  })

  it('recolhe a navegação e guarda só a preferência visual', async () => {
    const user = userEvent.setup()
    renderAt('/preview/workspace')
    const sidebar = await screen.findByRole('complementary', { name: 'Navegação da plataforma' })
    expect(sidebar).toHaveAttribute('data-collapsed', 'false')
    await user.click(within(sidebar).getByRole('button', { name: 'Recolher navegação' }))
    expect(sidebar).toHaveAttribute('data-collapsed', 'true')
    expect(window.localStorage.getItem(SIDEBAR_STORAGE_KEY)).toBe('collapsed')
    expect(window.localStorage.getItem('brasea.session')).toBeNull()
    expect(Object.keys(window.localStorage)).toEqual([SIDEBAR_STORAGE_KEY])
  })

  it('restaura a sidebar recolhida', async () => {
    window.localStorage.setItem(SIDEBAR_STORAGE_KEY, 'collapsed')
    renderAt('/preview/workspace')
    const sidebar = await screen.findByRole('complementary', { name: 'Navegação da plataforma' })
    expect(sidebar).toHaveAttribute('data-collapsed', 'true')
    expect(within(sidebar).getByRole('button', { name: 'Expandir navegação' })).toBeVisible()
    expect(within(sidebar).getByRole('img', { name: 'BRASEA' })).toHaveAttribute(
      'src',
      expect.stringMatching(/monograma/),
    )
  })

  it('abre a navegação mobile e leva ao módulo', async () => {
    const user = userEvent.setup()
    renderAt('/preview/workspace')
    await screen.findByRole('heading', { name: 'Olá, Helena.' })
    await user.click(screen.getByRole('button', { name: 'Abrir menu de navegação' }))
    const dialog = screen.getByRole('dialog', { name: 'Menu de navegação' })
    await user.click(within(dialog).getByRole('link', { name: 'Estoque' }))
    expect(await screen.findByRole('heading', { name: 'Estoque' })).toBeVisible()
    expect(screen.queryByRole('dialog', { name: 'Menu de navegação' })).not.toBeInTheDocument()
  })

  it('fecha o menu mobile com Escape', async () => {
    const user = userEvent.setup()
    renderAt('/preview/workspace')
    await screen.findByRole('heading', { name: 'Olá, Helena.' })
    await user.click(screen.getByRole('button', { name: 'Abrir menu de navegação' }))
    expect(screen.getByRole('dialog', { name: 'Menu de navegação' })).toBeVisible()
    await user.keyboard('{Escape}')
    expect(screen.queryByRole('dialog', { name: 'Menu de navegação' })).not.toBeInTheDocument()
  })

  it('abre a busca pelo botão, filtra, navega e devolve o foco', async () => {
    const user = userEvent.setup()
    renderAt('/preview/workspace')
    const search = await screen.findByRole('button', { name: /Buscar na BRASEA/ })
    await user.click(search)
    const dialog = await screen.findByRole('dialog', { name: 'Buscar na BRASEA' })
    const field = within(dialog).getByRole('combobox', { name: 'Buscar destino' })
    expect(field).toHaveFocus()
    await user.type(field, 'zzzz')
    expect(within(dialog).getByRole('status')).toHaveTextContent('Nenhum destino encontrado.')
    await user.clear(field)
    await user.type(field, 'estoque')
    expect(within(dialog).getByRole('option', { name: /Estoque/ })).toHaveAttribute(
      'aria-selected',
      'true',
    )
    await user.keyboard('{Enter}')
    expect(await screen.findByRole('heading', { name: 'Estoque' })).toBeVisible()
    expect(screen.queryByRole('dialog', { name: 'Buscar na BRASEA' })).not.toBeInTheDocument()
    expect(search).toHaveFocus()
  })

  it('abre a busca com Ctrl+K e Cmd+K e fecha com Escape', async () => {
    const user = userEvent.setup()
    renderAt('/preview/workspace')
    await screen.findByRole('heading', { name: 'Olá, Helena.' })
    await user.keyboard('{Control>}k{/Control}')
    expect(await screen.findByRole('dialog', { name: 'Buscar na BRASEA' })).toBeVisible()
    await user.keyboard('{Escape}')
    expect(screen.queryByRole('dialog', { name: 'Buscar na BRASEA' })).not.toBeInTheDocument()
    await user.keyboard('{Meta>}k{/Meta}')
    const dialog = await screen.findByRole('dialog', { name: 'Buscar na BRASEA' })
    await user.keyboard('{ArrowDown}{Enter}')
    expect(dialog).not.toBeInTheDocument()
    expect(await screen.findByRole('heading', { name: 'Gestão' })).toBeVisible()
  })

  it('mostra avisos de exemplo e marca um como lido só na tela', async () => {
    const user = userEvent.setup()
    renderAt('/preview/workspace')
    await screen.findByRole('heading', { name: 'Olá, Helena.' })
    await user.click(screen.getByRole('button', { name: /Avisos demonstrativos/ }))
    const dialog = screen.getByRole('dialog', { name: 'Avisos demonstrativos' })
    expect(within(dialog).getByText('Exemplo: estoque de muçarela')).toBeVisible()
    expect(within(dialog).getByText(/até a página ser atualizada/)).toBeVisible()
    await user.click(within(dialog).getAllByRole('button', { name: 'Marcar como lida' })[0]!)
    expect(within(dialog).getAllByRole('button', { name: 'Marcar como lida' })).toHaveLength(1)
  })

  it('encerra a pré-visualização voltando ao acesso, sem simular saída de sessão', async () => {
    const user = userEvent.setup()
    const router = renderAt('/preview/workspace')
    await screen.findByRole('heading', { name: 'Olá, Helena.' })
    await user.click(screen.getByRole('button', { name: /Helena Lima/ }))
    const dialog = screen.getByRole('dialog', { name: 'Perfil da pré-visualização' })
    expect(within(dialog).getByText('POS')).toBeVisible()
    expect(within(dialog).getAllByRole('button', { name: 'Abrir' })).toHaveLength(1)
    expect(within(dialog).getAllByRole('button', { name: 'Ver aviso' })).toHaveLength(2)
    expect(within(dialog).queryByRole('button', { name: /sair|logout/i })).not.toBeInTheDocument()
    await preloadAccessExperience()
    await user.click(within(dialog).getByRole('link', { name: 'Encerrar pré-visualização' }))
    expect(await screen.findByRole('heading', { name: 'Bem-vindo à sua operação.' })).toBeVisible()
    expect(router.state.location.pathname).toBe('/login')
    expect(window.localStorage.getItem('brasea.session')).toBeNull()
  }, 20000)

  it('alterna o tema e explica o contexto Forno 27', async () => {
    const user = userEvent.setup()
    renderAt('/preview/workspace')
    await screen.findByRole('heading', { name: 'Olá, Helena.' })
    await user.click(screen.getByTestId('theme-toggle'))
    expect(document.documentElement.dataset['theme']).toBe('dark')
    const sidebar = screen.getByRole('complementary', { name: 'Navegação da plataforma' })
    await user.click(within(sidebar).getByRole('button', { name: /Forno 27/ }))
    const dialog = screen.getByRole('dialog', { name: 'Contexto da organização' })
    expect(within(dialog).getByText('Unidade Centro')).toBeVisible()
    expect(within(dialog).getByText(/não concede acesso/)).toBeVisible()
  })
})

describe('contexto organizacional', () => {
  it('mostra vazio, carregamento e indisponibilidade sem inventar unidades', async () => {
    const user = userEvent.setup()
    const { rerender } = render(
      <OrganizationProvider
        value={{ status: 'empty', source: 'none', organization: null, unit: null }}
      >
        <OrganizationSwitcher />
      </OrganizationProvider>,
    )
    await user.click(screen.getByRole('button', { name: /contexto demonstrativo/i }))
    expect(screen.getByText('Nenhuma organização demonstrativa.')).toBeVisible()

    rerender(
      <OrganizationProvider
        value={{ status: 'loading', source: 'none', organization: null, unit: null }}
      >
        <OrganizationSwitcher />
      </OrganizationProvider>,
    )
    expect(screen.getByRole('status')).toHaveTextContent('Carregando contexto demonstrativo')

    rerender(
      <OrganizationProvider
        value={{ status: 'unavailable', source: 'none', organization: null, unit: null }}
      >
        <OrganizationSwitcher />
      </OrganizationProvider>,
    )
    expect(screen.getByRole('status')).toHaveTextContent('Contexto indisponível')
  })
})
