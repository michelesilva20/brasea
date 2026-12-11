import { useState } from 'react'
import { Link } from 'react-router'
import { ChevronDown, LogOut } from 'lucide-react'
import { Drawer } from '@brasea/ui'
import { useMediaQuery } from '../../../shared/hooks/useMediaQuery.ts'
import { readCsrfToken } from '../../authentication/session.ts'
import { useBusiness } from '../../organization/BusinessProvider.tsx'
import { availabilityLabel, visibleExperiences } from '../../workspace/catalog.ts'
import { AnchoredPanel } from '../../workspace/components/AnchoredPanel.tsx'
import { ApplicationSwitcher } from '../../workspace/components/ApplicationSwitcher.tsx'
import { useWorkspaceCatalog } from '../../workspace/useWorkspaceCatalog.ts'
import { useProfile } from '../ProfileProvider.tsx'
import { initials } from '../profile.ts'

const roleNames = {
  OWNER: 'Proprietário',
  MANAGER: 'Gestor',
  CASHIER: 'Caixa',
  KITCHEN: 'Cozinha',
} as const

function AccountBody({ name, onNavigate }: { name: string; onNavigate?: () => void }) {
  const { snapshot } = useProfile()
  const { access } = useBusiness()
  const resolved = useWorkspaceCatalog()
  const email =
    snapshot.status === 'ready' || snapshot.status === 'suspended' ? snapshot.profile.email : null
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

  return (
    <div className="flex flex-col gap-4">
      <div>
        <p className="m-0 text-sm font-semibold">{name}</p>
        {email ? <p className="m-0 mt-1 text-xs text-fg-muted">{email}</p> : null}
        {access.status === 'ready' ? (
          <p className="m-0 mt-1 text-xs text-fg-muted">{roleNames[access.role]}</p>
        ) : null}
      </div>
      <Link
        to="/app/account"
        className="brasea-halo-focus rounded-full text-sm font-medium text-primary"
        onClick={onNavigate}
      >
        Minha conta
      </Link>
      {launcher.length > 0 ? (
        <section aria-label="Experiências">
          <p className="m-0 mb-2 text-sm font-semibold">Experiências</p>
          <ApplicationSwitcher items={launcher} {...(onNavigate ? { onNavigate } : {})} />
        </section>
      ) : null}
      <form method="post" action="/api/v1/auth/logout">
        <input type="hidden" name="_csrf" value={readCsrfToken()} />
        <button
          type="submit"
          className="brasea-halo-focus inline-flex min-h-11 items-center gap-2 rounded-full text-sm font-semibold text-fg"
        >
          <LogOut aria-hidden="true" size={16} />
          Sair
        </button>
      </form>
    </div>
  )
}

/** Menu do perfil autenticado: nome real, conta, experiências autorizadas e saída. */
export function AccountMenu({ sessionName }: { sessionName: string }) {
  const { snapshot } = useProfile()
  const compact = useMediaQuery('(max-width: 767px)')
  const [open, setOpen] = useState(false)
  const close = () => setOpen(false)
  const name =
    snapshot.status === 'ready' || snapshot.status === 'suspended'
      ? snapshot.profile.displayName
      : sessionName

  const trigger = (
    <button
      type="button"
      aria-expanded={open}
      aria-haspopup="dialog"
      onClick={() => setOpen((value) => !value)}
      className="brasea-halo-focus ml-1 flex items-center gap-2.5 rounded-full py-1 pr-2 pl-1"
    >
      <span className="sr-only">Menu do perfil, </span>
      <span
        aria-hidden="true"
        className="grid size-10 place-items-center rounded-full bg-primary text-[0.8125rem] font-semibold text-on-primary"
      >
        {initials(name)}
      </span>
      <span className="hidden text-[0.875rem] font-medium text-fg md:inline">{name}</span>
      <ChevronDown aria-hidden="true" size={16} className="hidden text-fg-muted md:block" />
    </button>
  )

  if (compact) {
    return (
      <>
        {trigger}
        <Drawer open={open} onClose={close} title="Perfil">
          <AccountBody name={name} onNavigate={close} />
        </Drawer>
      </>
    )
  }

  return (
    <AnchoredPanel label="Perfil" open={open} onClose={close} trigger={trigger}>
      <AccountBody name={name} onNavigate={close} />
    </AnchoredPanel>
  )
}
