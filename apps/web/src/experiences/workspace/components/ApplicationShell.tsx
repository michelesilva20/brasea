import { Outlet } from 'react-router'
import { OrganizationProvider } from '../../../shared/context/OrganizationProvider.tsx'
import { ShellLayout } from './ShellLayout.tsx'
import { SidebarContent } from './Sidebar.tsx'
import { Topbar } from './Topbar.tsx'

/**
 * Casca permanente da pré-visualização. Continua montada entre as páginas `/preview`.
 * Não guarda sessão, permissão ou dado de negócio.
 */
export function ApplicationShell() {
  return (
    <OrganizationProvider>
      <ShellLayout
        sidebar={(slot) => <SidebarContent {...slot} />}
        topbar={(slot) => <Topbar {...slot} />}
      >
        <Outlet />
      </ShellLayout>
    </OrganizationProvider>
  )
}
