import type { Meta, StoryObj } from '@storybook/react-vite'
import { StatusBadge } from './Badge.tsx'
import { PageHeader } from './Experience.tsx'
import { InsightCard, StockPulse } from './Signature.tsx'
import { EmptyState } from './States.tsx'
import { Stepper } from './Stepper.tsx'

const meta = { title: 'Operational/Assinatura', component: StockPulse } satisfies Meta<
  typeof StockPulse
>
export default meta
type Story = StoryObj

export const Composicao: Story = {
  render: () => (
    <div className="flex max-w-xl flex-col gap-4">
      <PageHeader
        eyebrow="Forno 27"
        title="Estoque"
        description="Composição de exemplo, sem operação real."
      />
      <Stepper
        steps={[
          { id: '1', title: 'Contagem', state: 'completed' },
          { id: '2', title: 'Ajuste', state: 'current' },
          { id: '3', title: 'Confirmação', state: 'pending' },
        ]}
      />
      <StockPulse name="Muçarela" amount="3,8 kg" level={38} />
      <InsightCard title="Muçarela em 2 dias" text="Estoque abaixo do mínimo definido." />
      <StatusBadge status="preparo" />
      <EmptyState title="Nenhum pedido neste turno" />
    </div>
  ),
}
