import { useState } from 'react'
import { Link } from 'react-router'
import { ChevronDown } from 'lucide-react'
import { Drawer } from '@brasea/ui'
import { useMediaQuery } from '../../../shared/hooks/useMediaQuery.ts'
import { user } from '../data.ts'
import { AnchoredPanel } from './AnchoredPanel.tsx'
import { ApplicationSwitcher } from './ApplicationSwitcher.tsx'

function ProfileBody({ onNavigate }: { onNavigate?: () => void }) {
  return (
    <div className="flex flex-col gap-4">
      <div>
        <p className="m-0 text-sm font-semibold">{user.name}</p>
        <p className="m-0 mt-1 text-xs text-fg-muted">
          Perfil demonstrativo. Não há sessão nem edição de dados pessoais.
        </p>
      </div>
      <div>
        <p className="m-0 text-sm font-semibold">Preferências visuais</p>
        <p className="m-0 mt-1 text-xs text-fg-muted">
          O tema claro e escuro fica no botão ao lado, na barra superior.
        </p>
      </div>
      <Link
        to="/preview/management/settings"
        className="brasea-halo-focus rounded-full text-sm font-medium text-primary"
        onClick={onNavigate}
      >
        Configurações disponíveis
      </Link>
      <div>
        <p className="m-0 mb-2 text-sm font-semibold">Experiências</p>
        <ApplicationSwitcher onNavigate={onNavigate} />
      </div>
      <Link
        to="/login"
        className="brasea-halo-focus rounded-full text-sm font-semibold text-fg"
        onClick={onNavigate}
      >
        Encerrar pré-visualização
      </Link>
      <p className="m-0 text-xs text-fg-muted">
        Volta para a tela de acesso. Não encerra uma sessão, porque esta pré-visualização não tem
        sessão.
      </p>
    </div>
  )
}

/** Menu do perfil demonstrativo Helena Lima. */
export function ProfileMenu() {
  const compact = useMediaQuery('(max-width: 767px)')
  const [open, setOpen] = useState(false)
  const close = () => setOpen(false)

  const trigger = (
    <button
      type="button"
      aria-expanded={open}
      aria-haspopup="dialog"
      onClick={() => setOpen((value) => !value)}
      className="brasea-halo-focus ml-1 flex items-center gap-2.5 rounded-full py-1 pr-2 pl-1"
    >
      <span className="sr-only">Perfil da pré-visualização, </span>
      <span
        aria-hidden="true"
        className="grid size-10 place-items-center rounded-full bg-primary text-[0.8125rem] font-semibold text-on-primary"
      >
        {user.initials}
      </span>
      <span className="hidden text-[0.875rem] font-medium text-fg md:inline">{user.name}</span>
      <ChevronDown aria-hidden="true" size={16} className="hidden text-fg-muted md:block" />
    </button>
  )

  if (compact) {
    return (
      <>
        {trigger}
        <Drawer open={open} onClose={close} title="Perfil da pré-visualização">
          <ProfileBody onNavigate={close} />
        </Drawer>
      </>
    )
  }

  return (
    <AnchoredPanel label="Perfil da pré-visualização" open={open} onClose={close} trigger={trigger}>
      <ProfileBody onNavigate={close} />
    </AnchoredPanel>
  )
}
