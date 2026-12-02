import { useState } from 'react'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MetricCard } from './Card.tsx'
import { Modal } from './Modal.tsx'
import { Wizard, type WizardStep } from './Wizard.tsx'

describe('MetricCard', () => {
  it('mostra o valor recebido e o sentido da variação', () => {
    render(<MetricCard label="Pedidos" value="128" delta="+9,4%" trend="up" />)
    expect(screen.getByRole('heading', { name: 'Pedidos' })).toBeInTheDocument()
    expect(screen.getByText('128')).toBeInTheDocument()
    expect(screen.getByText(/Alta de/)).toBeInTheDocument()
  })

  it('mostra estados de carregamento, vazio e erro', () => {
    const { rerender } = render(<MetricCard label="Pedidos" loading />)
    expect(screen.queryByText('128')).not.toBeInTheDocument()
    rerender(<MetricCard label="Pedidos" empty />)
    expect(screen.getByText('Sem dados neste período.')).toBeInTheDocument()
    rerender(<MetricCard label="Pedidos" error="Não foi possível carregar." />)
    expect(screen.getByRole('alert')).toHaveTextContent('Não foi possível carregar.')
  })
})

function ModalHarness() {
  const [open, setOpen] = useState(false)
  return (
    <>
      <button type="button" onClick={() => setOpen(true)}>
        Abrir
      </button>
      <Modal
        open={open}
        onClose={() => setOpen(false)}
        title="Detalhe"
        description="Texto de apoio"
      >
        <button type="button">Ação interna</button>
      </Modal>
    </>
  )
}

describe('Modal', () => {
  it('prende o foco, fecha com Escape e devolve o foco', async () => {
    const user = userEvent.setup()
    render(<ModalHarness />)
    const opener = screen.getByRole('button', { name: 'Abrir' })
    await user.click(opener)
    const dialog = screen.getByRole('dialog', { name: 'Detalhe' })
    expect(dialog).toHaveAttribute('aria-modal', 'true')
    expect(dialog).toHaveAccessibleDescription('Texto de apoio')
    expect(dialog.contains(document.activeElement)).toBe(true)

    await user.tab()
    expect(dialog.contains(document.activeElement)).toBe(true)

    await user.keyboard('{Escape}')
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(opener).toHaveFocus()
  })
})

interface ProductDraft {
  name: string
  price: string
}

const steps: WizardStep<ProductDraft>[] = [
  {
    id: 'nome',
    title: 'Identidade',
    validate: (values) => (values.name.trim() ? null : 'Informe o nome do produto.'),
    content: ({ values, patch }) => (
      <label>
        Nome
        <input
          aria-label="Nome do produto"
          value={values.name}
          onChange={(event) => patch({ name: event.target.value })}
        />
      </label>
    ),
  },
  {
    id: 'preco',
    title: 'Preço',
    validate: (values) => (values.price.trim() ? null : 'Informe o preço.'),
    content: ({ values, patch }) => (
      <input
        aria-label="Preço"
        value={values.price}
        onChange={(event) => patch({ price: event.target.value })}
      />
    ),
  },
  {
    id: 'revisao',
    title: 'Revisão',
    content: ({ values }) => <p>Revisão de {values.name}</p>,
  },
]

describe('Wizard', () => {
  it('valida a etapa, preserva o valor ao voltar e confirma uma vez', async () => {
    const user = userEvent.setup()
    const onComplete = vi.fn()
    render(<Wizard steps={steps} initialValues={{ name: '', price: '' }} onComplete={onComplete} />)

    await user.click(screen.getByRole('button', { name: 'Avançar' }))
    expect(screen.getByRole('alert')).toHaveTextContent('Informe o nome do produto.')

    await user.type(screen.getByLabelText('Nome do produto'), 'Margherita')
    await user.click(screen.getByRole('button', { name: 'Avançar' }))
    expect(screen.getByLabelText('Preço')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Voltar' }))
    expect(screen.getByLabelText('Nome do produto')).toHaveValue('Margherita')

    await user.click(screen.getByRole('button', { name: 'Avançar' }))
    await user.type(screen.getByLabelText('Preço'), '42')
    await user.click(screen.getByRole('button', { name: 'Avançar' }))
    expect(screen.getByText('Revisão de Margherita')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Confirmar' }))
    expect(onComplete).toHaveBeenCalledTimes(1)
    expect(onComplete).toHaveBeenCalledWith({ name: 'Margherita', price: '42' })
  })
})
