import { Bell, ChevronDown, Menu, Search } from 'lucide-react'
import { IconButton, ThemeToggle } from '@brasea/ui'
import { user } from '../data.ts'

/** Barra superior: menu (mobile), busca, avisos, tema e perfil. Apenas interface. */
export function Topbar({ onOpenMenu }: { onOpenMenu: () => void }) {
  return (
    <header className="flex items-center gap-3 px-4 pt-5 sm:px-8 lg:px-10 lg:pt-7">
      <IconButton
        label="Abrir menu de navegação"
        variant="subtle"
        icon={<Menu size={20} />}
        onClick={onOpenMenu}
        className="lg:hidden"
      />

      <button
        type="button"
        aria-disabled="true"
        title="Busca indisponível nesta pré-visualização"
        className="ws-card brasea-halo-focus flex min-h-12 min-w-0 flex-1 cursor-default items-center gap-3 rounded-full! px-5 text-left text-[0.875rem] text-fg-muted sm:max-w-md"
      >
        <Search aria-hidden="true" size={18} strokeWidth={1.75} />
        <span className="flex-1 truncate">Buscar na BRASEA…</span>
        <kbd
          aria-hidden="true"
          className="hidden rounded-controls bg-elevated px-2 py-0.5 font-sans text-xs font-medium text-fg-muted sm:inline"
        >
          Ctrl K
        </kbd>
      </button>

      <p className="m-0 ml-auto hidden items-center gap-2 rounded-full border border-line bg-surface/70 px-3.5 py-1.5 text-xs font-medium text-fg-muted xl:inline-flex">
        <span aria-hidden="true" className="size-1.5 rounded-full bg-warning" />
        Pré-visualização · dados de exemplo
      </p>

      <div className="ml-auto flex items-center gap-2 xl:ml-0">
        <IconButton
          label="Avisos (sem novidades nesta pré-visualização)"
          variant="subtle"
          icon={
            <span className="relative inline-flex">
              <Bell size={20} strokeWidth={1.75} />
              <span
                aria-hidden="true"
                className="absolute -top-0.5 -right-0.5 size-2 rounded-full bg-primary ring-2 ring-surface"
              />
            </span>
          }
        />
        <ThemeToggle />
        <button
          type="button"
          aria-disabled="true"
          title="Perfil indisponível nesta pré-visualização"
          className="brasea-halo-focus ml-1 flex cursor-default items-center gap-2.5 rounded-full py-1 pr-2 pl-1"
        >
          <span
            aria-hidden="true"
            className="grid size-10 place-items-center rounded-full bg-primary text-[0.8125rem] font-semibold text-on-primary"
          >
            {user.initials}
          </span>
          <span className="hidden text-[0.875rem] font-medium text-fg md:inline">{user.name}</span>
          <ChevronDown aria-hidden="true" size={16} className="hidden text-fg-muted md:block" />
        </button>
      </div>
    </header>
  )
}
