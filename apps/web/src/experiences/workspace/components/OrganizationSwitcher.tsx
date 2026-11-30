import { useId, useState } from 'react'
import { ChevronsUpDown, Store } from 'lucide-react'
import { Modal, cn } from '@brasea/ui'
import { useOrganization } from '../../../shared/context/OrganizationProvider.tsx'

/**
 * Abre o contexto demonstrativo. Não troca unidade de verdade e não autoriza acesso.
 * A fixture vigente é Forno 27 / Unidade Centro.
 */
export function OrganizationSwitcher({ collapsed = false }: { collapsed?: boolean }) {
  const context = useOrganization()
  const [open, setOpen] = useState(false)
  const titleId = useId()
  const name = context.organization?.name ?? 'Organização'
  const place = context.unit?.name ?? 'Unidade'

  return (
    <>
      <button
        type="button"
        aria-haspopup="dialog"
        aria-expanded={open}
        onClick={() => setOpen(true)}
        className={cn(
          'ws-card ws-lift brasea-halo-focus flex w-full items-center gap-3 p-3 text-left',
          collapsed && 'justify-center px-2',
        )}
      >
        <span className="sr-only">Abrir contexto demonstrativo. </span>
        <span
          aria-hidden="true"
          className="grid size-10 shrink-0 place-items-center rounded-cards bg-primary/10 text-primary"
        >
          <Store size={20} strokeWidth={1.75} />
        </span>
        {collapsed ? (
          <span className="sr-only">
            {name}, {place}
          </span>
        ) : (
          <>
            <span className="min-w-0 flex-1 leading-tight">
              <span className="block truncate text-[0.875rem] font-semibold text-fg">{name}</span>
              <span className="flex items-center gap-1.5 text-xs text-fg-muted">
                <span aria-hidden="true" className="size-1.5 rounded-full bg-success" />
                {place}
              </span>
            </span>
            <ChevronsUpDown aria-hidden="true" size={16} className="shrink-0 text-fg-muted" />
          </>
        )}
      </button>
      <Modal open={open} onClose={() => setOpen(false)} title="Contexto da organização" size="sm">
        <div aria-labelledby={titleId} className="flex flex-col gap-3">
          <p id={titleId} className="m-0 text-sm text-fg-muted">
            Fixture de pré-visualização. Esta tela não concede acesso e não escolhe uma unidade
            autorizada.
          </p>
          {context.status === 'loading' ? (
            <p role="status" aria-busy="true" className="m-0 text-sm">
              Carregando contexto demonstrativo…
            </p>
          ) : null}
          {context.status === 'empty' ? (
            <p role="status" className="m-0 text-sm">
              Nenhuma organização demonstrativa.
            </p>
          ) : null}
          {context.status === 'unavailable' ? (
            <p role="status" className="m-0 text-sm">
              Contexto indisponível nesta pré-visualização.
            </p>
          ) : null}
          {context.status === 'ready' && context.organization && context.unit ? (
            <div className="rounded-cards border border-line px-4 py-3">
              <p className="m-0 text-sm font-semibold">{context.organization.name}</p>
              <p className="m-0 mt-1 text-sm text-fg-muted">{context.unit.name}</p>
              <p className="m-0 mt-2 text-xs text-fg-muted">Única unidade desta fixture.</p>
            </div>
          ) : null}
        </div>
      </Modal>
    </>
  )
}
