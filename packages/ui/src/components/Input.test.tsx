import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Checkbox } from './Checkbox.tsx'
import { FormField } from './FormField.tsx'
import { IconButton } from './IconButton.tsx'
import { Input } from './Input.tsx'
import { PasswordInput } from './PasswordInput.tsx'

describe('Input', () => {
  it('associa o label ao campo', () => {
    render(<Input label="E-mail profissional" />)
    expect(screen.getByLabelText('E-mail profissional')).toBeInTheDocument()
  })

  it('renderiza o rótulo flutuante dentro da superfície do campo', () => {
    render(<Input label="E-mail profissional" />)
    const input = screen.getByLabelText('E-mail profissional')
    const shell = input.closest('.brasea-field')
    expect(shell).not.toBeNull()
    expect(shell?.querySelector('label.brasea-float-label')).toHaveTextContent(
      'E-mail profissional',
    )
  })

  it('marca o campo com ícone à esquerda para o rótulo não encostar no ícone', () => {
    render(
      <>
        <Input label="Com ícone" leadingIcon={<svg />} />
        <Input label="Sem ícone" />
      </>,
    )
    expect(screen.getByLabelText('Com ícone').closest('.brasea-field')).toHaveAttribute(
      'data-leading',
      'true',
    )
    expect(screen.getByLabelText('Sem ícone').closest('.brasea-field')).not.toHaveAttribute(
      'data-leading',
    )
  })

  it('marca campo obrigatório com aria-required sem expor o asterisco', () => {
    render(<Input label="Nome" required />)
    const input = screen.getByLabelText(/Nome/)
    expect(input).toBeRequired()
    expect(input).toHaveAttribute('aria-required', 'true')
  })

  it('exibe o erro com aria-invalid e aria-describedby, em região aria-live', () => {
    render(<Input label="E-mail" errorMessage="Informe seu e-mail" />)
    const input = screen.getByLabelText('E-mail')
    expect(input).toHaveAttribute('aria-invalid', 'true')
    const message = screen.getByText('Informe seu e-mail')
    expect(input.getAttribute('aria-describedby')).toContain(message.closest('p')!.id)
    expect(message.closest('[aria-live="polite"]')).not.toBeNull()
  })

  it('combina texto de apoio e erro em aria-describedby', () => {
    render(<Input label="Campo" helperText="Ajuda" errorMessage="Erro" />)
    const describedBy = screen.getByLabelText('Campo').getAttribute('aria-describedby') ?? ''
    expect(describedBy.split(' ')).toHaveLength(2)
  })

  it('aceita digitação e respeita disabled', async () => {
    render(
      <>
        <Input label="Ativo" />
        <Input label="Inativo" disabled />
      </>,
    )
    await userEvent.type(screen.getByLabelText('Ativo'), 'abc')
    expect(screen.getByLabelText('Ativo')).toHaveValue('abc')
    expect(screen.getByLabelText('Inativo')).toBeDisabled()
  })
})

describe('PasswordInput', () => {
  it('inicia oculto e alterna a visibilidade preservando o valor', async () => {
    render(<PasswordInput label="Senha" />)
    const input = screen.getByLabelText('Senha')
    await userEvent.type(input, 'segredo')
    expect(input).toHaveAttribute('type', 'password')

    const toggle = screen.getByRole('button', { name: 'Mostrar senha' })
    expect(toggle).toHaveAttribute('aria-pressed', 'false')
    await userEvent.click(toggle)

    expect(input).toHaveAttribute('type', 'text')
    expect(input).toHaveValue('segredo')
    expect(screen.getByRole('button', { name: 'Ocultar senha' })).toHaveAttribute(
      'aria-pressed',
      'true',
    )
  })

  it('usa autocomplete current-password e desativa correção automática', () => {
    render(<PasswordInput label="Senha" />)
    const input = screen.getByLabelText('Senha')
    expect(input).toHaveAttribute('autocomplete', 'current-password')
    expect(input).toHaveAttribute('spellcheck', 'false')
  })
})

describe('FormField', () => {
  it('fornece id e atributos aria ao controle', () => {
    render(
      <FormField label="Rótulo" helperText="Apoio" errorMessage="Falhou" required>
        {(control) => <input {...control} />}
      </FormField>,
    )
    const input = screen.getByLabelText(/Rótulo/)
    expect(input).toHaveAttribute('aria-invalid', 'true')
    expect(input).toHaveAttribute('aria-required', 'true')
    expect(screen.getByText('Apoio')).toBeInTheDocument()
    expect(screen.getByText('Falhou')).toBeInTheDocument()
  })

  it('indica "(opcional)" quando solicitado', () => {
    render(
      <FormField label="Complemento" showOptional>
        {(control) => <input {...control} />}
      </FormField>,
    )
    expect(screen.getByText('(opcional)')).toBeInTheDocument()
  })
})

describe('Checkbox', () => {
  it('alterna pelo clique no label e pelo teclado', async () => {
    render(<Checkbox label="Lembrar dispositivo" />)
    const box = screen.getByRole('checkbox', { name: 'Lembrar dispositivo' })
    await userEvent.click(screen.getByText('Lembrar dispositivo'))
    expect(box).toBeChecked()
    await userEvent.keyboard(' ')
    expect(box).not.toBeChecked()
    await userEvent.tab()
    await userEvent.tab({ shift: true })
    expect(box).toHaveFocus()
    await userEvent.keyboard(' ')
    expect(box).toBeChecked()
  })

  it('respeita disabled', () => {
    render(<Checkbox label="Bloqueado" disabled />)
    expect(screen.getByRole('checkbox')).toBeDisabled()
  })
})

describe('IconButton', () => {
  it('expõe o nome acessível e aciona onClick', async () => {
    const onClick = vi.fn()
    render(<IconButton label="Fechar" icon={<svg />} onClick={onClick} />)
    await userEvent.click(screen.getByRole('button', { name: 'Fechar' }))
    expect(onClick).toHaveBeenCalledTimes(1)
  })
})
