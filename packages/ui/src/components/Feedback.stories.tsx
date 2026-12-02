import type { Meta, StoryObj } from '@storybook/react-vite'
import { Plus } from 'lucide-react'
import { Alert } from './Alert.tsx'
import { Heading, Text } from './Typography.tsx'
import { IconButton } from './IconButton.tsx'
import { Logo } from './Logo.tsx'
import { Spinner } from './Spinner.tsx'
import { ThemeToggle } from './ThemeToggle.tsx'

const meta = {
  title: 'Componentes/Feedback e base',
  component: Alert,
} satisfies Meta<typeof Alert>

export default meta
type Story = StoryObj<typeof meta>

export const Alertas: Story = {
  render: () => (
    <div className="flex max-w-xl flex-col gap-3">
      <Alert variant="info" title="Informação">
        Integração de acesso em preparação.
      </Alert>
      <Alert variant="success" title="Sucesso">
        Preferências salvas.
      </Alert>
      <Alert variant="warning" title="Atenção">
        Recuperação indisponível no momento.
      </Alert>
      <Alert variant="error" title="Erro">
        Não foi possível concluir.
      </Alert>
    </div>
  ),
}

export const Tipografia: Story = {
  render: () => (
    <div className="flex flex-col gap-3">
      <Heading as="h1" size="display">
        Display
      </Heading>
      <Heading as="h1" size="h1">
        Bom ter você aqui.
      </Heading>
      <Heading size="title">Título de experiência</Heading>
      <Heading size="h2">Título H2</Heading>
      <Heading size="h3">Título H3</Heading>
      <Text>Texto de corpo.</Text>
      <Text variant="lead">Texto de apoio de destaque.</Text>
      <Text variant="muted">Texto de apoio.</Text>
      <Text variant="small">Nota discreta.</Text>
      <Text variant="caption">Legenda</Text>
      <Text variant="overline">BRASEA / Acesso</Text>
    </div>
  ),
}

export const Marca: Story = {
  render: () => (
    <div className="flex flex-col gap-6">
      <Logo context="canvas" height={48} />
      <div className="rounded-editorial bg-[var(--brasea-color-brasa)] p-6">
        <Logo context="editorial" height={48} />
      </div>
    </div>
  ),
}

export const Controles: Story = {
  render: () => (
    <div className="flex items-center gap-4">
      <ThemeToggle />
      <IconButton label="Adicionar" icon={<Plus size={20} />} variant="outline" />
      `n <IconButton label="Adicionar (discreto)" icon={<Plus size={20} />} variant="subtle" />
      <Spinner label="Carregando" size={28} className="text-primary" />
    </div>
  ),
}
