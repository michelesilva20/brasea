import type { Meta, StoryObj } from '@storybook/react-vite'
import { MetricCard } from './Card.tsx'

const meta = { title: 'Surfaces/MetricCard', component: MetricCard } satisfies Meta<
  typeof MetricCard
>
export default meta
type Story = StoryObj<typeof meta>

export const Assinatura: Story = {
  args: { label: 'Faturamento', value: 'R$ 24.580', delta: '+12,8%', trend: 'up', signature: true },
}

export const Carregando: Story = { args: { label: 'Pedidos', loading: true } }
export const Vazio: Story = { args: { label: 'Pedidos', empty: true } }
export const Erro: Story = { args: { label: 'Pedidos', error: 'Não foi possível carregar.' } }
