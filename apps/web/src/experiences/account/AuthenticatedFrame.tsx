import { useEffect } from 'react'
import { Outlet, useLocation, useOutletContext } from 'react-router'
import type { SessionSnapshot } from '../authentication/session.ts'
import { BusinessProvider, useBusiness } from '../organization/BusinessProvider.tsx'
import { commandEntries, rememberDestination } from '../workspace/catalog.ts'
import { ShellLayout } from '../workspace/components/ShellLayout.tsx'
import { SidebarContent } from '../workspace/components/Sidebar.tsx'
import { Topbar } from '../workspace/components/Topbar.tsx'
import { useWorkspaceCatalog } from '../workspace/useWorkspaceCatalog.ts'
import { ProfileProvider } from './ProfileProvider.tsx'
import { AccountMenu } from './shell/AccountMenu.tsx'
import { BusinessContextCard } from './shell/BusinessContextCard.tsx'
import { authenticatedNavigation, continuationFor } from './shell/navigation.tsx'
import { OperationNotices } from './shell/OperationNotices.tsx'

type AuthenticatedSession = Extract<SessionSnapshot, { status: 'authenticated' }>

/**
 * Área autenticada na casca aprovada (sidebar, barra superior, busca e cartão Bloom).
 * Os itens vêm das permissões efetivas do vínculo atual; nada vem dos dados de exemplo.
 */
export function AuthenticatedFrame() {
  const session = useOutletContext<AuthenticatedSession>()
  return (
    <ProfileProvider>
      <BusinessProvider>
        <AuthenticatedShell session={session} />
      </BusinessProvider>
    </ProfileProvider>
  )
}

function AuthenticatedShell({ session }: { session: AuthenticatedSession }) {
  const { can, access } = useBusiness()
  const resolved = useWorkspaceCatalog()
  const { pathname } = useLocation()
  const { primary, footer } = authenticatedNavigation(can)

  useEffect(() => {
    const id = continuationFor(pathname)
    if (id) rememberDestination(id)
  }, [pathname])

  return (
    <ShellLayout
      contentAs="div"
      contentClassName="pb-12 lg:px-2"
      paletteEntries={commandEntries(resolved, access.permissions)}
      sidebar={(slot) => (
        <SidebarContent
          {...slot}
          primary={primary}
          footer={footer}
          context={
            <BusinessContextCard
              collapsed={slot.collapsed}
              {...(slot.onToggle ? { onExpand: slot.onToggle } : {})}
            />
          }
        />
      )}
      topbar={(slot) => (
        <Topbar
          {...slot}
          notice={null}
          notifications={<OperationNotices />}
          profile={<AccountMenu sessionName={session.displayName} />}
        />
      )}
    >
      <Outlet context={session} />
    </ShellLayout>
  )
}
