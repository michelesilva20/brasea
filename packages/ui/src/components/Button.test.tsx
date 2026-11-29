import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Button } from './Button.tsx'

describe('Button', () => {
  it('renderiza o rótulo e usa type="button" por padrão', () => {
    render(<Button>Acessar</Button>)
    const button = screen.getByRole('button', { name: 'Acessar' })
    expect(button).toHaveAttribute('type', 'button')
  })

  it.each(['primary', 'secondary', 'outline', 'ghost', 'destructive'] as const)(
    'aceita a variante %s',
    (variant) => {
      render(<Button variant={variant}>Ação</Button>)
      expect(screen.getByRole('button', { name: 'Ação' })).toBeInTheDocument()
    },
  )

  it('dispara onClick quando ativo', async () => {
    const onClick = vi.fn()
    render(<Button onClick={onClick}>Clique</Button>)
    await userEvent.click(screen.getByRole('button'))
    expect(onClick).toHaveBeenCalledTimes(1)
  })

  it('não dispara onClick quando desabilitado', async () => {
    const onClick = vi.fn()
    render(
      <Button disabled onClick={onClick}>
        Clique
      </Button>,
    )
    await userEvent.click(screen.getByRole('button'))
    expect(onClick).not.toHaveBeenCalled()
    expect(screen.getByRole('button')).toBeDisabled()
  })

  it('em loading mantém o foco, sinaliza aria-busy/aria-disabled e ignora cliques', async () => {
    const onClick = vi.fn()
    render(
      <Button loading onClick={onClick}>
        Entrar
      </Button>,
    )
    const button = screen.getByRole('button', { name: 'Entrar' })
    expect(button).toHaveAttribute('aria-busy', 'true')
    expect(button).toHaveAttribute('aria-disabled', 'true')
    expect(button).not.toBeDisabled()
    await userEvent.click(button)
    expect(onClick).not.toHaveBeenCalled()
  })

  it('é acionável pelo teclado', async () => {
    const onClick = vi.fn()
    render(<Button onClick={onClick}>Teclado</Button>)
    await userEvent.tab()
    expect(screen.getByRole('button')).toHaveFocus()
    await userEvent.keyboard('{Enter}')
    expect(onClick).toHaveBeenCalledTimes(1)
  })

  it('oculta ícones decorativos dos leitores de tela', () => {
    render(<Button rightIcon={<svg data-testid="icon" />}>Ir</Button>)
    expect(screen.getByTestId('icon').closest('[aria-hidden="true"]')).not.toBeNull()
  })
})
