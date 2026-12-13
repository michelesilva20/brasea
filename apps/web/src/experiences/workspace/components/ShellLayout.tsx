import { Suspense, useEffect, useRef, useState, type ReactNode, type Ref } from 'react'
import { X } from 'lucide-react'
import { IconButton, PageLoadingState, cn } from '@brasea/ui'
import { useSidebarPreference } from '../../../shared/hooks/useSidebarPreference.ts'
import type { CommandEntry } from '../catalog.ts'
import { CommandPalette } from './CommandPalette.tsx'

const FOCUSABLE =
  'a[href], button:not([disabled]), textarea:not([disabled]), input:not([disabled]), select:not([disabled]), [tabindex]:not([tabindex="-1"])'

export interface SidebarSlot {
  collapsed: boolean
  showCollapse: boolean
  onToggle?: () => void
  onNavigate?: () => void
}

export interface TopbarSlot {
  onOpenMenu: () => void
  onOpenSearch: () => void
  searchRef: Ref<HTMLButtonElement>
}

/**
 * Casca aprovada (29/11/2026): sidebar fixa, gaveta no celular, barra superior e busca.
 * Serve à pré-visualização e à área autenticada; quem a usa decide o conteúdo de cada parte.
 * `contentAs="div"` mantém um único `<main>` quando as páginas já declaram o seu.
 */
export function ShellLayout({
  sidebar,
  topbar,
  paletteEntries,
  contentAs = 'main',
  contentClassName,
  children,
}: {
  sidebar: (slot: SidebarSlot) => ReactNode
  topbar: (slot: TopbarSlot) => ReactNode
  paletteEntries?: CommandEntry[]
  contentAs?: 'main' | 'div'
  contentClassName?: string
  children: ReactNode
}) {
  const { collapsed, toggle } = useSidebarPreference()
  const [menuOpen, setMenuOpen] = useState(false)
  const [paletteOpen, setPaletteOpen] = useState(false)
  const drawerRef = useRef<HTMLDivElement>(null)
  const searchRef = useRef<HTMLButtonElement>(null)

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault()
        setPaletteOpen((open) => !open)
      }
    }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [])

  useEffect(() => {
    if (!menuOpen) return
    const root = drawerRef.current
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    const focusable = () =>
      root
        ? [...root.querySelectorAll<HTMLElement>(FOCUSABLE)].filter(
            (element) => element.tabIndex !== -1,
          )
        : []
    focusable()[0]?.focus()
    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setMenuOpen(false)
        return
      }
      if (event.key !== 'Tab' || !root) return
      const items = focusable()
      if (items.length === 0) return
      const first = items[0]!
      const last = items[items.length - 1]!
      if (event.shiftKey && document.activeElement === first) {
        event.preventDefault()
        last.focus()
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault()
        first.focus()
      }
    }
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('keydown', onKey)
      document.body.style.overflow = previousOverflow
    }
  }, [menuOpen])

  const Content = contentAs

  return (
    <div className="ws-canvas min-h-dvh overflow-x-clip text-fg">
      <a
        href="#conteudo"
        className="sr-only focus:not-sr-only focus:fixed focus:top-3 focus:left-3 focus:z-[60] focus:rounded-full focus:bg-surface focus:px-4 focus:py-2 focus:text-sm focus:font-medium focus:text-fg focus:shadow-lg"
      >
        Ir para o conteúdo
      </a>

      <aside
        aria-label="Navegação da plataforma"
        data-collapsed={collapsed ? 'true' : 'false'}
        // A sidebar rola sozinha quando a lista passa da altura da tela.
        // eslint-disable-next-line jsx-a11y/no-noninteractive-tabindex
        tabIndex={0}
        className={cn(
          'shell-sidebar fixed inset-y-0 left-0 z-30 hidden overflow-x-hidden overflow-y-auto border-r border-line/70 bg-surface/55 backdrop-blur-xl lg:block',
          collapsed ? 'w-[4.75rem]' : 'w-[17.5rem]',
        )}
      >
        {sidebar({ collapsed, showCollapse: true, onToggle: toggle })}
      </aside>

      {menuOpen ? (
        <div
          className="fixed inset-0 z-50 lg:hidden"
          role="dialog"
          aria-modal="true"
          aria-label="Menu de navegação"
        >
          <button
            type="button"
            tabIndex={-1}
            aria-label="Fechar menu"
            className="absolute inset-0 bg-carvao/50 backdrop-blur-sm"
            onClick={() => setMenuOpen(false)}
          />
          <div
            ref={drawerRef}
            className="absolute inset-y-0 left-0 w-[17.5rem] max-w-[86vw] overflow-y-auto bg-canvas shadow-2xl"
          >
            <IconButton
              label="Fechar menu"
              variant="ghost"
              icon={<X size={20} />}
              onClick={() => setMenuOpen(false)}
              className="absolute top-4 right-3 z-10"
            />
            {sidebar({
              collapsed: false,
              showCollapse: false,
              onNavigate: () => setMenuOpen(false),
            })}
          </div>
        </div>
      ) : null}

      <div className={cn('shell-main min-w-0', collapsed ? 'lg:pl-[4.75rem]' : 'lg:pl-[17.5rem]')}>
        {topbar({
          onOpenMenu: () => setMenuOpen(true),
          onOpenSearch: () => setPaletteOpen(true),
          searchRef,
        })}
        <Content
          id="conteudo"
          tabIndex={-1}
          className={cn(
            'mx-auto w-full max-w-[96rem] min-w-0 outline-none',
            contentClassName ?? 'px-4 pt-6 pb-12 sm:px-8 lg:px-10',
          )}
        >
          <Suspense fallback={<PageLoadingState label="Carregando a página" />}>
            {children}
          </Suspense>
        </Content>
      </div>

      <CommandPalette
        open={paletteOpen}
        onClose={() => setPaletteOpen(false)}
        {...(paletteEntries ? { entries: paletteEntries } : {})}
      />
    </div>
  )
}
