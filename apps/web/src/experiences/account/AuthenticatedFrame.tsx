import { useEffect, useState } from 'react'
import { NavLink, Outlet, useOutletContext } from 'react-router'
import { Popover, ThemeToggle } from '@brasea/ui'
import { readCsrfToken, type SessionSnapshot } from '../authentication/session.ts'
import { BusinessProvider, useBusiness } from '../organization/BusinessProvider.tsx'
import { BusinessSwitchers } from '../organization/BusinessSwitchers.tsx'
import { ProfileProvider, useProfile } from './ProfileProvider.tsx'
import { initials } from './profile.ts'
import {
  availabilityLabel,
  commandEntries,
  rememberDestination,
  visibleExperiences,
} from '../workspace/catalog.ts'
import { ApplicationSwitcher } from '../workspace/components/ApplicationSwitcher.tsx'
import { CommandPalette } from '../workspace/components/CommandPalette.tsx'
import { useWorkspaceCatalog } from '../workspace/useWorkspaceCatalog.ts'

export function AuthenticatedFrame() {
  const session = useOutletContext<Extract<SessionSnapshot, { status: 'authenticated' }>>()
  return (
    <ProfileProvider>
      <BusinessProvider>
        <div className="ws-canvas min-h-dvh overflow-x-clip text-fg">
          <a
            href="#conteudo"
            className="sr-only focus:not-sr-only focus:fixed focus:top-3 focus:left-3 focus:z-[60] focus:rounded-full focus:bg-surface focus:px-4 focus:py-2 focus:text-sm focus:font-medium focus:text-fg focus:shadow-lg"
          >
            Ir para o conteúdo
          </a>
          <AuthenticatedBar sessionName={session.displayName} />
          <div id="conteudo">
            <Outlet context={session} />
          </div>
        </div>
      </BusinessProvider>
    </ProfileProvider>
  )
}

function AuthenticatedBar({ sessionName }: { sessionName: string }) {
  const { snapshot } = useProfile()
  const { can, access } = useBusiness()
  const resolved = useWorkspaceCatalog()
  const [searchOpen, setSearchOpen] = useState(false)
  const name =
    snapshot.status === 'ready' || snapshot.status === 'suspended'
      ? snapshot.profile.displayName
      : sessionName
  const launcher = visibleExperiences(resolved)
    .filter((item) => item.group === 'launcher')
    .map((item) => ({
      id: item.id,
      label: item.displayName,
      description: item.description,
      path: item.availability === 'AVAILABLE' ? item.destination : null,
      available: item.availability === 'AVAILABLE',
      status: availabilityLabel(item.availability),
    }))

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault()
        setSearchOpen(true)
      }
    }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [])

  return (
    <header className="ws-canvas flex flex-wrap items-center gap-x-4 gap-y-3 px-4 pt-5 sm:px-8">
      <div className="flex flex-wrap items-center gap-3">
        <BusinessSwitchers />
        {launcher.length > 0 ? (
          <Popover label="Experiências" content={<ApplicationSwitcher items={launcher} />}>
            <span className="inline-flex min-h-11 items-center px-3 text-sm font-medium">
              Experiências
            </span>
          </Popover>
        ) : null}
      </div>
      <nav className="flex flex-wrap items-center gap-3 sm:ml-auto" aria-label="Conta">
        <button
          type="button"
          className="brasea-halo-focus min-h-11 rounded-full px-3 text-sm font-medium text-fg"
          aria-keyshortcuts="Control+K"
          onClick={() => setSearchOpen(true)}
        >
          Buscar
        </button>
        {can('management.access') && can('catalog.read') ? (
          <NavLink
            to="/app/management/products"
            onClick={() => rememberDestination('management')}
            className="brasea-halo-focus rounded-full text-sm font-medium text-fg"
          >
            Catálogo
          </NavLink>
        ) : null}
        {can('management.access') && can('ingredients.read') ? (
          <NavLink
            to="/app/management/ingredients"
            onClick={() => rememberDestination('management')}
            className="brasea-halo-focus rounded-full text-sm font-medium text-fg"
          >
            Ingredientes
          </NavLink>
        ) : null}
        {can('organization.update') ? (
          <NavLink
            to="/app/settings/organization"
            onClick={() => rememberDestination('organization')}
            className="brasea-halo-focus rounded-full text-sm font-medium text-fg"
          >
            Empresa
          </NavLink>
        ) : null}
        {can('unit.create') ? (
          <NavLink
            to="/app/settings/units"
            onClick={() => rememberDestination('units')}
            className="brasea-halo-focus rounded-full text-sm font-medium text-fg"
          >
            Unidades
          </NavLink>
        ) : null}
        {can('membership.read') ? (
          <NavLink
            to="/app/settings/team"
            onClick={() => rememberDestination('team')}
            className="brasea-halo-focus rounded-full text-sm font-medium text-fg"
          >
            Equipe
          </NavLink>
        ) : null}
        <NavLink
          to="/app/workspace"
          className="brasea-halo-focus rounded-full text-sm font-medium text-fg"
        >
          Início
        </NavLink>
        <NavLink
          to="/app/account"
          onClick={() => rememberDestination('account')}
          className="brasea-halo-focus rounded-full text-sm font-medium text-primary"
        >
          Minha conta
        </NavLink>
        <ThemeToggle />
        <span
          aria-hidden="true"
          className="grid size-10 place-items-center rounded-full bg-primary text-[0.8125rem] font-semibold text-on-primary"
        >
          {initials(name)}
        </span>
        <span className="hidden text-sm font-medium md:inline">{name}</span>
        <form method="post" action="/api/v1/auth/logout">
          <input type="hidden" name="_csrf" value={readCsrfToken()} />
          <button
            type="submit"
            className="brasea-halo-focus min-h-11 rounded-full px-3 text-sm font-medium text-primary"
          >
            Sair
          </button>
        </form>
      </nav>
      <CommandPalette
        open={searchOpen}
        onClose={() => setSearchOpen(false)}
        entries={commandEntries(resolved, access.permissions)}
      />
    </header>
  )
}
