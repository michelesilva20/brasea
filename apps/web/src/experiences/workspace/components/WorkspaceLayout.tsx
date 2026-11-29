import { useEffect, useRef, useState } from 'react'
import { Outlet } from 'react-router'
import { X } from 'lucide-react'
import { IconButton } from '@brasea/ui'
import { SidebarContent } from './Sidebar.tsx'
import { Topbar } from './Topbar.tsx'

/**
 * Casca visual da plataforma (pré-visualização): navegação lateral, barra superior e área de
 * conteúdo sobre um canvas quente e contínuo. Não há sessão, autenticação ou rota protegida: a
 * rota é apenas uma demonstração do layout com dados de exemplo.
 */
export function WorkspaceLayout() {
  const [menuOpen, setMenuOpen] = useState(false)
  const closeRef = useRef<HTMLButtonElement>(null)

  useEffect(() => {
    if (!menuOpen) return
    closeRef.current?.focus()
    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setMenuOpen(false)
    }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [menuOpen])

  return (
    <div className="ws-canvas min-h-dvh text-fg">
      <a
        href="#conteudo"
        className="sr-only focus:not-sr-only focus:fixed focus:top-3 focus:left-3 focus:z-[60] focus:rounded-full focus:bg-surface focus:px-4 focus:py-2 focus:text-sm focus:font-medium focus:text-fg focus:shadow-lg"
      >
        Ir para o conteúdo
      </a>

      <div className="fixed inset-y-0 left-0 z-30 hidden w-[17.5rem] border-r border-line/70 bg-surface/55 backdrop-blur-xl lg:block">
        <SidebarContent />
      </div>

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
          <div className="absolute inset-y-0 left-0 w-[17.5rem] max-w-[86vw] overflow-y-auto bg-canvas shadow-2xl">
            <IconButton
              ref={closeRef}
              label="Fechar menu"
              variant="ghost"
              icon={<X size={20} />}
              onClick={() => setMenuOpen(false)}
              className="absolute top-4 right-3 z-10"
            />
            <SidebarContent onNavigate={() => setMenuOpen(false)} />
          </div>
        </div>
      ) : null}

      <div className="lg:pl-[17.5rem]">
        <Topbar onOpenMenu={() => setMenuOpen(true)} />
        <main
          id="conteudo"
          tabIndex={-1}
          className="mx-auto w-full max-w-[96rem] px-4 pt-6 pb-12 outline-none sm:px-8 lg:px-10"
        >
          <Outlet />
        </main>
      </div>
    </div>
  )
}
