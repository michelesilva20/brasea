import type { ReactNode } from 'react'
import { NavLink } from 'react-router'
import {
  ChefHat,
  ChevronsUpDown,
  FileText,
  LayoutGrid,
  Package,
  Receipt,
  Settings,
  Store,
  TrendingUp,
  Users,
  UtensilsCrossed,
  Wallet,
  ArrowUpRight,
} from 'lucide-react'
import { Logo, cn } from '@brasea/ui'
import { unit } from '../data.ts'
import { BloomMark, PetalShape } from './BloomMark.tsx'

interface NavEntry {
  label: string
  icon: ReactNode
  to?: string
  badge?: string
}

const ICON = { size: 19, strokeWidth: 1.75 } as const

const primary: NavEntry[] = [
  { label: 'Visão geral', icon: <LayoutGrid {...ICON} />, to: '/preview/workspace' },
  { label: 'Produtos', icon: <UtensilsCrossed {...ICON} /> },
  { label: 'Estoque', icon: <Package {...ICON} /> },
  { label: 'Pedidos', icon: <Receipt {...ICON} />, badge: '8' },
  { label: 'Vendas', icon: <TrendingUp {...ICON} /> },
  { label: 'Operação', icon: <ChefHat {...ICON} /> },
  { label: 'Equipe', icon: <Users {...ICON} /> },
  { label: 'Financeiro', icon: <Wallet {...ICON} /> },
  { label: 'Relatórios', icon: <FileText {...ICON} /> },
]

const itemClass =
  'ws-nav-item brasea-halo-focus flex min-h-11 w-full items-center gap-3 rounded-full px-4 text-left text-[0.875rem] font-medium text-fg-muted'

function NavItem({ entry, onNavigate }: { entry: NavEntry; onNavigate?: () => void }) {
  const content = (
    <>
      <span aria-hidden="true" className="inline-flex">
        {entry.icon}
      </span>
      <span className="flex-1">{entry.label}</span>
      {entry.badge ? (
        <span className="grid min-w-5 place-items-center rounded-full bg-primary px-1.5 text-[0.6875rem] leading-5 font-semibold text-on-primary">
          {entry.badge}
        </span>
      ) : null}
    </>
  )

  if (entry.to) {
    return (
      <NavLink to={entry.to} end onClick={onNavigate} className={itemClass}>
        {content}
      </NavLink>
    )
  }
  // Módulos ainda não autorizados: visíveis na navegação, porém sem destino.
  return (
    <button
      type="button"
      aria-disabled="true"
      title="Módulo ainda não disponível nesta pré-visualização"
      className={cn(itemClass, 'cursor-default')}
    >
      {content}
    </button>
  )
}

/** Navegação lateral: marca, unidade, módulos e convite ao Bloom. */
export function SidebarContent({ onNavigate }: { onNavigate?: () => void }) {
  return (
    <div className="flex h-full flex-col gap-6 px-5 pt-7 pb-5">
      <Logo height={30} className="ml-1 self-start" />

      <button
        type="button"
        aria-disabled="true"
        title="Troca de unidade indisponível nesta pré-visualização"
        className="ws-card ws-lift brasea-halo-focus flex w-full cursor-default items-center gap-3 p-3 text-left"
      >
        <span
          aria-hidden="true"
          className="grid size-10 place-items-center rounded-cards bg-primary/10 text-primary"
        >
          <Store size={20} strokeWidth={1.75} />
        </span>
        <span className="flex-1 leading-tight">
          <span className="block text-[0.875rem] font-semibold text-fg">{unit.name}</span>
          <span className="flex items-center gap-1.5 text-xs text-fg-muted">
            <span aria-hidden="true" className="size-1.5 rounded-full bg-success" />
            {unit.place}
          </span>
        </span>
        <ChevronsUpDown aria-hidden="true" size={16} className="text-fg-muted" />
      </button>

      <nav aria-label="Navegação principal" className="-mr-1 flex flex-1 flex-col gap-1 pr-1">
        {primary.map((entry) => (
          <NavItem key={entry.label} entry={entry} onNavigate={onNavigate} />
        ))}
        <div aria-hidden="true" className="my-2 h-px bg-line/70" />
        <button
          type="button"
          aria-disabled="true"
          title="Módulo ainda não disponível nesta pré-visualização"
          className={cn(itemClass, 'cursor-default')}
        >
          <BloomMark size={20} />
          <span className="flex-1 leading-tight">
            Bloom
            <span className="block text-[0.6875rem] font-normal text-fg-muted">
              Inteligência operacional
            </span>
          </span>
        </button>
        <button
          type="button"
          aria-disabled="true"
          title="Módulo ainda não disponível nesta pré-visualização"
          className={cn(itemClass, 'mt-auto cursor-default')}
        >
          <Settings {...ICON} aria-hidden="true" />
          <span className="flex-1">Configurações</span>
        </button>
      </nav>

      <div className="ws-kpi-hero relative isolate overflow-hidden rounded-panels p-5">
        <PetalShape
          rotation={90}
          className="pointer-events-none absolute -right-6 -bottom-8 -z-10 size-28 text-creme/25"
        />
        <PetalShape
          rotation={0}
          className="pointer-events-none absolute right-6 -bottom-12 -z-10 size-24 text-terracota/60"
        />
        <p className="m-0 max-w-[10rem] text-[0.9375rem] leading-snug font-semibold tracking-[-0.01em]">
          A inteligência da sua operação.
        </p>
        <span
          aria-hidden="true"
          className="mt-4 inline-grid size-9 place-items-center rounded-full bg-creme/95 text-brasa"
        >
          <ArrowUpRight size={18} />
        </span>
      </div>
    </div>
  )
}
