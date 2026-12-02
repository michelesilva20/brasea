import type { Meta, StoryObj } from '@storybook/react-vite'
import { LayoutGrid } from 'lucide-react'
import { Breadcrumb, SidebarItem } from './Navigation.tsx'
import { EmptyPageState, PageErrorState, PageHeader, PageLoadingState } from './Experience.tsx'

const meta = {
  title: 'Patterns/Página',
} satisfies Meta

export default meta
type Story = StoryObj

export const Cabecalho: Story = {
  render: () => (
    <div className="flex max-w-3xl flex-col gap-4">
      <Breadcrumb
        items={[
          { label: 'Pré-visualização' },
          { label: 'Gestão' },
          { label: 'Produtos', current: true },
        ]}
      />
      <PageHeader
        eyebrow="Pré-visualização"
        title="Produtos"
        description="Módulo ainda não disponível nesta pré-visualização."
      />
      <EmptyPageState
        title="Módulo indisponível"
        description="Nenhuma função de negócio foi implementada."
      />
    </div>
  ),
}

export const Carregando: Story = {
  render: () => <PageLoadingState label="Carregando a página" />,
}

export const Erro: Story = {
  render: () => <PageErrorState title="Não foi possível abrir esta página." />,
}

export const ItemDeNavegacao: Story = {
  name: 'Sidebar item',
  render: () => (
    <div className="flex w-72 flex-col gap-2">
      <SidebarItem icon={<LayoutGrid size={19} />} label="Visão geral" current />
      <SidebarItem icon={<LayoutGrid size={19} />} label="Pedidos" badge="8" />
    </div>
  ),
}
