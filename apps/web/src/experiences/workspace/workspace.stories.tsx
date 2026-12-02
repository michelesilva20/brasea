import type { Meta, StoryObj } from '@storybook/react-vite'
import { MemoryRouter } from 'react-router'
import { resolveExperience, type ExperienceDefinition } from './catalog.ts'
import { ExperienceCard } from './components/ExperienceCard.tsx'
import { QuickAction } from './components/QuickAction.tsx'
import { WorkspaceEmptyState } from './components/WorkspaceEmptyState.tsx'
import { WorkspaceHero } from './components/WorkspaceHero.tsx'

const management: ExperienceDefinition = {
  id: 'management',
  displayName: 'Management',
  description: 'Gestão da operação. O módulo ainda não está implementado.',
  destination: null,
  requiredPermissions: ['management.access'],
  requiresOrganization: true,
  requiresUnit: false,
  implemented: false,
  group: 'launcher',
  order: 10,
}

const account: ExperienceDefinition = {
  id: 'account',
  displayName: 'Minha conta',
  description: 'Nome e dados do perfil persistido.',
  destination: '/app/account',
  requiredPermissions: [],
  requiresOrganization: false,
  requiresUnit: false,
  implemented: true,
  group: 'space',
  order: 50,
}

const meta = {
  title: 'Plataforma/Workspace',
  decorators: [
    (Story) => (
      <MemoryRouter>
        <div className="ws-canvas max-w-5xl text-fg">
          <Story />
        </div>
      </MemoryRouter>
    ),
  ],
} satisfies Meta

export default meta
type Story = StoryObj

export const Hero: Story = {
  render: () => (
    <WorkspaceHero
      name="Usuário da plataforma"
      organization="Casa Aurora Editada"
      unit="Unidade Aurora Centro"
      membership="proprietário"
    />
  ),
}

export const CartaoDisponivel: Story = {
  render: () => (
    <ExperienceCard
      experience={resolveExperience(account, {
        permissions: [],
        hasOrganization: true,
        hasUnit: true,
      })}
    />
  ),
}

export const CartaoIndisponivel: Story = {
  render: () => (
    <ExperienceCard
      experience={resolveExperience(management, {
        permissions: ['management.access'],
        hasOrganization: true,
        hasUnit: true,
      })}
    />
  ),
}

export const AcaoRapida: Story = {
  render: () => (
    <QuickAction to="/app/account" experienceId="account">
      Minha conta
    </QuickAction>
  ),
}

export const EstadoVazio: Story = {
  render: () => (
    <WorkspaceEmptyState
      title="Acesso indisponível"
      description="Esta área não faz parte do vínculo atual."
    />
  ),
}
