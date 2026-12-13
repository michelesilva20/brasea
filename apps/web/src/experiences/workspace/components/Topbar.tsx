import type { ReactNode, Ref } from 'react'
import { Menu, Search } from 'lucide-react'
import { IconButton, ThemeToggle } from '@brasea/ui'
import { NotificationCenter } from './NotificationCenter.tsx'
import { ProfileMenu } from './ProfileMenu.tsx'

const previewNotice = (
  <p className="m-0 ml-auto hidden items-center gap-2 rounded-full border border-line bg-surface/70 px-3.5 py-1.5 text-xs font-medium text-fg-muted xl:inline-flex">
    <span aria-hidden="true" className="size-1.5 rounded-full bg-warning" />
    Pré-visualização · dados de exemplo
  </p>
)

/**
 * Barra superior aprovada. Permanece no fluxo. Sem `notifications`/`profile`, usa os
 * avisos e o perfil demonstrativos; `notice={null}` retira o selo de pré-visualização.
 */
export function Topbar({
  onOpenMenu,
  onOpenSearch,
  searchRef,
  notice = previewNotice,
  notifications = <NotificationCenter />,
  profile = <ProfileMenu />,
}: {
  onOpenMenu: () => void
  onOpenSearch: () => void
  searchRef?: Ref<HTMLButtonElement>
  notice?: ReactNode
  notifications?: ReactNode
  profile?: ReactNode
}) {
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
        ref={searchRef}
        type="button"
        onClick={onOpenSearch}
        className="ws-card brasea-halo-focus flex min-h-12 min-w-0 flex-1 cursor-pointer items-center gap-3 rounded-full! px-5 text-left text-[0.875rem] text-fg-muted sm:max-w-md"
      >
        <Search aria-hidden="true" size={18} strokeWidth={1.75} />
        <span className="sr-only">Abrir busca. </span>
        <span className="flex-1 truncate">Buscar na BRASEA…</span>
        <kbd
          aria-hidden="true"
          className="hidden rounded-controls bg-elevated px-2 py-0.5 font-sans text-xs font-medium text-fg-muted sm:inline"
        >
          Ctrl K
        </kbd>
      </button>

      {notice}

      <div
        className={
          notice ? 'ml-auto flex items-center gap-2 xl:ml-0' : 'ml-auto flex items-center gap-2'
        }
      >
        {notifications}
        <ThemeToggle />
        {profile}
      </div>
    </header>
  )
}
