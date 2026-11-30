import type { ReactNode } from 'react'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { ThemeProvider } from '@brasea/ui'
import { LoginForm } from './components/LoginForm.tsx'
import { ForgotPasswordForm } from './components/ForgotPasswordForm.tsx'

function renderFixture(node: ReactNode) {
  const router = createMemoryRouter([{ path: '/', element: node }], { initialEntries: ['/'] })
  render(
    <ThemeProvider defaultMode="light">
      <RouterProvider router={router} />
    </ThemeProvider>,
  )
}

describe('fixture visual do formulário', () => {
  it('valida os campos e não envia credenciais', async () => {
    const fetchSpy = vi.fn()
    vi.stubGlobal('fetch', fetchSpy)
    renderFixture(<LoginForm />)
    await userEvent.click(screen.getByRole('button', { name: 'Acessar meu espaço' }))
    expect(await screen.findByText('Informe seu e-mail')).toBeInTheDocument()
    expect(screen.getByText('Informe sua senha')).toBeInTheDocument()
    expect(fetchSpy).not.toHaveBeenCalled()
    vi.unstubAllGlobals()
  })

  it('alterna a visibilidade da senha', async () => {
    renderFixture(<LoginForm />)
    const password = screen.getByLabelText(/Senha/)
    expect(password).toHaveAttribute('type', 'password')
    await userEvent.click(screen.getByRole('button', { name: 'Mostrar senha' }))
    expect(password).toHaveAttribute('type', 'text')
  })

  it('a recuperação demonstrativa não simula envio', async () => {
    const fetchSpy = vi.fn()
    vi.stubGlobal('fetch', fetchSpy)
    renderFixture(<ForgotPasswordForm />)
    await userEvent.click(screen.getByRole('button', { name: 'Recuperar acesso' }))
    expect(await screen.findByText('Informe seu e-mail')).toBeInTheDocument()
    expect(fetchSpy).not.toHaveBeenCalled()
    vi.unstubAllGlobals()
  })
})
