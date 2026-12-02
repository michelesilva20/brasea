import type { Meta, StoryObj } from '@storybook/react-vite'
import { Heading, Text } from './Typography.tsx'

const meta = {
  title: 'Foundations/Identidade',
  component: Heading,
} satisfies Meta<typeof Heading>

export default meta
type Story = StoryObj

const swatches = [
  ['Brasa', 'bg-brasa'],
  ['Terracota', 'bg-terracota'],
  ['Creme', 'bg-creme'],
  ['Carvão', 'bg-carvao'],
] as const

export const Apresentacao: Story = {
  render: () => (
    <div className="flex max-w-3xl flex-col gap-6">
      <Heading as="h1" size="title">
        BRASEA Design System
      </Heading>
      <Text variant="lead">
        Fundação visual da plataforma. A tipografia em uso é Poppins, por instrução da proprietária.
        O kit oficial continua registrando Plus Jakarta Sans e não é alterado.
      </Text>
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
        {swatches.map(([name, tone]) => (
          <div key={name} className="brasea-card overflow-hidden">
            <div className={`h-16 ${tone}`} />
            <p className="m-0 px-3 py-2 text-sm font-medium">{name}</p>
          </div>
        ))}
      </div>
    </div>
  ),
}
