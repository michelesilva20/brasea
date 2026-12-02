import type { Meta, StoryObj } from '@storybook/react-vite'
import { Mail } from 'lucide-react'
import { Checkbox } from './Checkbox.tsx'
import { FormField } from './FormField.tsx'
import { Input } from './Input.tsx'
import { PasswordInput } from './PasswordInput.tsx'

const meta = {
  title: 'Componentes/Campos',
  component: Input,
  args: { label: 'E-mail profissional', placeholder: 'voce@empresa.com' },
  decorators: [
    (Story) => (
      <div className="max-w-[var(--brasea-form-max-width)]">
        <Story />
      </div>
    ),
  ],
} satisfies Meta<typeof Input>

export default meta
type Story = StoryObj<typeof meta>

export const Padrao: Story = {}
export const ComApoio: Story = { args: { helperText: 'Use o e-mail vinculado à sua conta.' } }
export const ComIcone: Story = { args: { leadingIcon: <Mail size={20} /> } }
export const Obrigatorio: Story = { args: { required: true } }
export const Erro: Story = { args: { required: true, errorMessage: 'Informe um e-mail válido' } }
export const Desabilitado: Story = { args: { disabled: true } }
export const SomenteLeitura: Story = { args: { readOnly: true, defaultValue: 'voce@empresa.com' } }

export const Senha: Story = {
  render: () => <PasswordInput label="Senha" placeholder="Sua senha" required />,
}

export const SenhaComErro: Story = {
  render: () => <PasswordInput label="Senha" required errorMessage="Informe sua senha" />,
}

export const CampoGenerico: Story = {
  render: () => (
    <FormField label="Observações" helperText="Opcional" showOptional>
      {(control) => (
        <textarea
          {...control}
          rows={3}
          className="w-full rounded-controls border border-line-control bg-surface p-3 text-fg"
        />
      )}
    </FormField>
  ),
}

export const CaixaDeSelecao: Story = {
  render: () => (
    <div className="flex flex-col gap-2">
      <Checkbox label="Lembrar deste dispositivo" />
      <Checkbox label="Marcado" defaultChecked />
      <Checkbox label="Desabilitado" disabled />
    </div>
  ),
}
