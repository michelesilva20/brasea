import type { ReactNode } from 'react'
import { ChevronLeft, ChevronRight } from 'lucide-react'
import { cn } from '../cn.ts'
import { IconButton } from './IconButton.tsx'

export function SidebarItem({
  icon,
  label,
  current = false,
  badge,
  onClick,
}: {
  icon?: ReactNode
  label: string
  current?: boolean
  badge?: string
  onClick?: () => void
}) {
  return (
    <button
      type="button"
      aria-current={current ? 'page' : undefined}
      onClick={onClick}
      className={cn(
        'brasea-halo-focus flex min-h-11 w-full items-center gap-3 rounded-full px-4 text-left text-[0.875rem] font-medium',
        current ? 'bg-primary/10 text-primary' : 'text-fg-muted hover:bg-primary/6 hover:text-fg',
      )}
    >
      {icon ? <span aria-hidden="true">{icon}</span> : null}
      <span className="flex-1">{label}</span>
      {badge ? (
        <span className="grid min-w-5 place-items-center rounded-full bg-primary px-1.5 text-[0.6875rem] leading-5 font-semibold text-on-primary">
          {badge}
        </span>
      ) : null}
    </button>
  )
}

export function Breadcrumb({ items }: { items: { label: string; current?: boolean }[] }) {
  return (
    <nav aria-label="Trilha">
      <ol className="m-0 flex list-none flex-wrap gap-2 p-0 text-sm text-fg-muted">
        {items.map((item, index) => (
          <li key={item.label} className="flex items-center gap-2">
            {index > 0 ? <span aria-hidden="true">/</span> : null}
            {item.current ? (
              <span aria-current="page" className="font-medium text-fg">
                {item.label}
              </span>
            ) : (
              <span>{item.label}</span>
            )}
          </li>
        ))}
      </ol>
    </nav>
  )
}

export function Tabs({
  label,
  value,
  onChange,
  tabs,
}: {
  label: string
  value: string
  onChange: (value: string) => void
  tabs: { id: string; label: string }[]
}) {
  return (
    <div role="tablist" aria-label={label} className="flex gap-1 border-b border-line">
      {tabs.map((tab) => {
        const selected = tab.id === value
        return (
          <button
            key={tab.id}
            type="button"
            role="tab"
            aria-selected={selected}
            onClick={() => onChange(tab.id)}
            className={cn(
              'brasea-halo-focus -mb-px min-h-11 border-b-2 px-4 text-sm font-medium',
              selected ? 'border-primary text-primary' : 'border-transparent text-fg-muted',
            )}
          >
            {tab.label}
          </button>
        )
      })}
    </div>
  )
}

export function Pagination({
  page,
  pages,
  onPage,
}: {
  page: number
  pages: number
  onPage: (page: number) => void
}) {
  return (
    <nav aria-label="Paginação" className="flex items-center gap-2">
      <IconButton
        label="Página anterior"
        icon={<ChevronLeft size={18} />}
        disabled={page <= 1}
        onClick={() => onPage(page - 1)}
      />
      <span className="text-sm font-medium" aria-live="polite">
        {page} de {pages}
      </span>
      <IconButton
        label="Próxima página"
        icon={<ChevronRight size={18} />}
        disabled={page >= pages}
        onClick={() => onPage(page + 1)}
      />
    </nav>
  )
}
