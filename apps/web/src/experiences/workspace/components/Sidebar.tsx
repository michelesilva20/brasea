import { useState, type ReactNode } from 'react'
import { createPortal } from 'react-dom'
import { Link, useLocation } from 'react-router'
import { ArrowUpRight, PanelLeftClose, PanelLeftOpen } from 'lucide-react'
import { MONOGRAM_VIEWBOX, monograms } from '@brasea/brand-assets'
import { IconButton, Logo, cn, useTheme } from '@brasea/ui'
import { sidebarItems } from '../../../shared/navigation/registry.ts'
import { navigationIcon } from '../navigation-icons.tsx'
import { PetalShape } from './BloomMark.tsx'
import { OrganizationSwitcher } from './OrganizationSwitcher.tsx'

const itemClass =
  'ws-nav-item brasea-halo-focus relative flex min-h-11 w-full items-center gap-3 rounded-full px-4 text-left text-[0.875rem] font-medium text-fg-muted'

function RailTip({ label, children }: { label: string; children: ReactNode }) {
  const [point, setPoint] = useState<{ top: number; left: number } | null>(null)

  return (
    <span
      className="flex"
      onMouseEnter={(event) => {
        const rect = event.currentTarget.getBoundingClientRect()
        setPoint({ top: rect.top + rect.height / 2, left: rect.right + 8 })
      }}
      onMouseLeave={() => setPoint(null)}
      onFocusCapture={(event) => {
        const rect = event.currentTarget.getBoundingClientRect()
        setPoint({ top: rect.top + rect.height / 2, left: rect.right + 8 })
      }}
      onBlurCapture={() => setPoint(null)}
    >
      {children}
      {point
        ? createPortal(
            <span
              aria-hidden="true"
              style={{ top: point.top, left: point.left }}
              className="pointer-events-none fixed z-[var(--brasea-z-toast)] -translate-y-1/2 rounded-cards bg-carvao px-2.5 py-1 text-xs font-medium whitespace-nowrap text-creme"
            >
              {label}
            </span>,
            document.body,
          )
        : null}
    </span>
  )
}

/** Item da navegação lateral. Metadado de interface: quem monta a lista decide a permissão. */
export interface SidebarItem {
  id: string
  label: string
  path: string
  hint?: string
  badge?: string
  icon?: ReactNode
  /** Outros caminhos que mantêm o item ativo, como subpáginas da mesma seção. */
  activePrefixes?: string[]
}

function NavItem({
  item,
  collapsed,
  onNavigate,
}: {
  item: SidebarItem
  collapsed: boolean
  onNavigate?: () => void
}) {
  const { pathname } = useLocation()
  const active =
    pathname === item.path ||
    (item.activePrefixes ?? []).some(
      (prefix) => pathname === prefix || pathname.startsWith(`${prefix}/`),
    )
  const link = (
    <Link
      to={item.path}
      aria-current={active ? 'page' : undefined}
      title={collapsed ? item.label : undefined}
      onClick={onNavigate}
      className={cn(
        itemClass,
        collapsed && 'justify-center px-2',
        item.id === 'settings' && 'mt-auto',
      )}
    >
      <span aria-hidden="true" className="inline-flex shrink-0">
        {item.icon ?? navigationIcon(item.id)}
      </span>
      <span className={cn('leading-tight', collapsed ? 'sr-only' : 'min-w-0 flex-1')}>
        {item.label}
        {item.hint ? (
          <span className="block text-[0.6875rem] font-normal text-fg-muted">{item.hint}</span>
        ) : null}
      </span>
      {item.badge ? (
        <span
          className={cn(
            collapsed
              ? 'sr-only'
              : 'grid min-w-5 place-items-center rounded-full bg-primary px-1.5 text-[0.6875rem] leading-5 font-semibold text-on-primary',
          )}
        >
          {item.badge}
        </span>
      ) : null}
      {collapsed && item.badge ? (
        <span
          aria-hidden="true"
          className="absolute top-1.5 right-1.5 size-1.5 rounded-full bg-primary"
        />
      ) : null}
    </Link>
  )

  if (!collapsed) return link
  return <RailTip label={item.label}>{link}</RailTip>
}

function BrandMark({ collapsed }: { collapsed: boolean }) {
  const { resolvedTheme } = useTheme()
  if (!collapsed) return <Logo height={30} className="ml-1 self-start" />
  const variant = resolvedTheme === 'dark' ? 'negativo' : 'principal'
  const height = 28
  const width = Math.round((height * MONOGRAM_VIEWBOX.width) / MONOGRAM_VIEWBOX.height)
  return (
    <img
      src={monograms[variant]}
      alt="BRASEA"
      width={width}
      height={height}
      data-logo-variant={variant}
      draggable={false}
      className="self-center"
    />
  )
}

/**
 * Navegação lateral aprovada, com rotas e recolhimento. Sem `primary`/`footer`/`context`,
 * mantém os destinos e o contexto demonstrativo da pré-visualização.
 */
export function SidebarContent({
  collapsed = false,
  showCollapse = false,
  onToggle,
  onNavigate,
  primary = sidebarItems('primary'),
  footer = sidebarItems('footer'),
  context,
}: {
  collapsed?: boolean
  showCollapse?: boolean
  onToggle?: () => void
  onNavigate?: () => void
  primary?: SidebarItem[]
  footer?: SidebarItem[]
  context?: ReactNode
}) {
  return (
    <div
      className={cn('flex h-full min-h-0 flex-col gap-6 pt-7 pb-5', collapsed ? 'px-2' : 'px-5')}
    >
      <div className={cn('relative', collapsed && 'flex flex-col items-center gap-3')}>
        <BrandMark collapsed={collapsed} />
        {showCollapse ? (
          <IconButton
            label={collapsed ? 'Expandir navegação' : 'Recolher navegação'}
            variant="subtle"
            icon={
              collapsed ? (
                <PanelLeftOpen size={18} strokeWidth={1.75} />
              ) : (
                <PanelLeftClose size={18} strokeWidth={1.75} />
              )
            }
            onClick={onToggle}
            className={collapsed ? '' : 'absolute top-0 right-0'}
          />
        ) : null}
      </div>

      {context ?? <OrganizationSwitcher collapsed={collapsed} />}

      <nav
        aria-label="Navegação principal"
        className={cn('flex min-h-0 flex-1 flex-col gap-1', !collapsed && '-mr-1 pr-1')}
      >
        {primary.map((item) => (
          <NavItem key={item.id} item={item} collapsed={collapsed} onNavigate={onNavigate} />
        ))}
        {footer.length > 0 ? <div aria-hidden="true" className="my-2 h-px bg-line/70" /> : null}
        {footer.map((item) => (
          <NavItem key={item.id} item={item} collapsed={collapsed} onNavigate={onNavigate} />
        ))}
      </nav>

      {collapsed ? null : (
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
      )}
    </div>
  )
}
