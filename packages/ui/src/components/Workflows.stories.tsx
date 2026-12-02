import type { Meta, StoryObj } from '@storybook/react-vite'
import { SectionCard } from './Card.tsx'
import { Wizard } from './Wizard.tsx'

const meta = { title: 'Workflows/Wizard', component: Wizard } satisfies Meta<typeof Wizard>
export default meta
type Story = StoryObj

export const CadastroDeProduto: Story = {
  render: () => (
    <SectionCard title="Cadastro de produto">
      <Wizard
        steps={[
          {
            id: 'nome',
            title: 'Identidade',
            description: 'Nome do item',
            validate: (values: { name: string }) => (values.name.trim() ? null : 'Informe o nome.'),
            content: ({ values, patch }) => (
              <label className="flex flex-col gap-2 text-sm font-medium">
                Nome
                <input
                  className="min-h-11 rounded-panels border border-line-control bg-canvas px-3"
                  value={values.name}
                  onChange={(event) => patch({ name: event.target.value })}
                />
              </label>
            ),
          },
          {
            id: 'preco',
            title: 'Preço',
            content: () => <p className="m-0 text-sm">Preço de exemplo, sem persistência.</p>,
          },
          {
            id: 'revisao',
            title: 'Revisão',
            content: ({ values }) => (
              <p className="m-0 text-sm">
                Revisar {values.name || 'o produto'} antes de confirmar.
              </p>
            ),
          },
        ]}
        initialValues={{ name: '' }}
        onComplete={async () => undefined}
      />
    </SectionCard>
  ),
}
