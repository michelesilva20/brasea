import { NavLink, Outlet, useOutletContext } from 'react-router'
import { ThemeToggle } from '@brasea/ui'
import { readCsrfToken, type SessionSnapshot } from '../authentication/session.ts'
import { BusinessProvider } from '../organization/BusinessProvider.tsx'
import { BusinessSwitchers } from '../organization/BusinessSwitchers.tsx'
import { useBusiness } from '../organization/BusinessProvider.tsx'
import { ProfileProvider, useProfile } from './ProfileProvider.tsx'
import { initials } from './profile.ts'

export function AuthenticatedFrame() {
  const session = useOutletContext<Extract<SessionSnapshot, { status: 'authenticated' }>>()
  return (
    <ProfileProvider>
      <BusinessProvider>
        <AuthenticatedBar sessionName={session.displayName} />
        <Outlet />
      </BusinessProvider>
    </ProfileProvider>
  )
}

function AuthenticatedBar({ sessionName }: { sessionName: string }) {
  const { snapshot } = useProfile()
  const { can } = useBusiness()
  const name =
    snapshot.status === 'ready' || snapshot.status === 'suspended'
      ? snapshot.profile.displayName
      : sessionName
  return (
    <header className="ws-canvas flex flex-col gap-3 px-4 pt-5 sm:flex-row sm:items-center sm:px-8">
      <BusinessSwitchers />
      <nav className="flex flex-wrap items-center gap-3 sm:ml-auto" aria-label="Conta">
        {can('organization.update') ? (
          <NavLink
            to="/app/settings/organization"
            className="brasea-halo-focus rounded-full text-sm font-medium text-fg"
          >
            Empresa
          </NavLink>
        ) : null}
        {can('membership.read') ? (
          <NavLink
            to="/app/settings/team"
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
    </header>
  )
}
