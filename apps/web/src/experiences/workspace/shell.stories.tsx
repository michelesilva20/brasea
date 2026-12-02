import type { Meta, StoryObj } from '@storybook/react-vite'
import { MemoryRouter } from 'react-router'
import { OrganizationProvider } from '../../shared/context/OrganizationProvider.tsx'
import { ApplicationSwitcher } from './components/ApplicationSwitcher.tsx'
import { CommandPalette } from './components/CommandPalette.tsx'
import { NotificationCenter } from './components/NotificationCenter.tsx'
import { OrganizationSwitcher } from './components/OrganizationSwitcher.tsx'
import { ProfileMenu } from './components/ProfileMenu.tsx'
import { SidebarContent } from './components/Sidebar.tsx'
import './workspace.css'

const meta = {
  title: 'Plataforma/Casca',
  decorators: [
    (Story) => (
      <MemoryRouter initialEntries={['/preview/workspace']}>
        <OrganizationProvider>
          <div className="ws-canvas min-h-[36rem] p-6 text-fg">
            <Story />
          </div>
        </OrganizationProvider>
      </MemoryRouter>
    ),
  ],
} satisfies Meta

export default meta
type Story = StoryObj

export const SidebarExpandida: Story = {
  render: () => (
    <div className="h-[36rem] w-[17.5rem] overflow-hidden rounded-panels border border-line bg-surface/70">
      <SidebarContent />
    </div>
  ),
}

export const SidebarRecolhida: Story = {
  render: () => (
    <div className="h-[36rem] w-[4.75rem] overflow-hidden rounded-panels border border-line bg-surface/70">
      <SidebarContent collapsed showCollapse />
    </div>
  ),
}

export const Organizacao: Story = {
  render: () => (
    <div className="w-[17.5rem]">
      <OrganizationSwitcher />
    </div>
  ),
}

export const Experiencias: Story = {
  render: () => (
    <div className="w-[22rem]">
      <ApplicationSwitcher />
    </div>
  ),
}

export const Avisos: Story = {
  render: () => <NotificationCenter />,
}

export const Perfil: Story = {
  render: () => <ProfileMenu />,
}

export const Busca: Story = {
  render: () => <CommandPalette open onClose={() => undefined} />,
}
