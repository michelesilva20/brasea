import { useLocation, useNavigate } from 'react-router'
import { cn } from '@brasea/ui'
import { experiences } from '../../../shared/navigation/registry.ts'
import { rememberDestination } from '../catalog.ts'
import { experienceIcon } from '../navigation-icons.tsx'

export interface SwitcherItem {
  id: string
  label: string
  description: string
  path: string | null
  available: boolean
  status: string
}

/** Alternância entre experiências. Sem `items`, mantém a pré-visualização. */
export function ApplicationSwitcher({
  onNavigate,
  items,
}: {
  onNavigate?: () => void
  items?: SwitcherItem[]
}) {
  if (items) return <AuthorizedSwitcher items={items} onNavigate={onNavigate} />
  return <PreviewSwitcher onNavigate={onNavigate} />
}

function AuthorizedSwitcher({
  items,
  onNavigate,
}: {
  items: SwitcherItem[]
  onNavigate?: () => void
}) {
  const navigate = useNavigate()
  const { pathname } = useLocation()
  return (
    <ul className="m-0 flex list-none flex-col gap-2 p-0">
      {items.map((item) => {
        const current = item.path ? pathname === item.path : false
        return (
          <li
            key={item.id}
            className="flex items-start gap-3 rounded-cards border border-line/80 px-3 py-2.5"
          >
            <span aria-hidden="true" className="mt-0.5 text-primary">
              {experienceIcon(item.id)}
            </span>
            <span className="min-w-0 flex-1">
              <span className="block text-sm font-semibold">{item.label}</span>
              <span className="mt-0.5 block text-xs leading-snug text-fg-muted">
                {item.description}
              </span>
              <span className="mt-1 block text-[0.6875rem] font-medium text-fg-muted">
                {item.status}
              </span>
            </span>
            {item.available && item.path ? (
              <button
                type="button"
                aria-current={current ? 'page' : undefined}
                className="brasea-halo-focus mt-0.5 shrink-0 rounded-full px-2 py-1 text-xs font-semibold text-primary"
                onClick={() => {
                  rememberDestination(item.id)
                  navigate(item.path!)
                  onNavigate?.()
                }}
              >
                Abrir
              </button>
            ) : null}
          </li>
        )
      })}
    </ul>
  )
}

function PreviewSwitcher({ onNavigate }: { onNavigate?: () => void }) {
  const navigate = useNavigate()
  const { pathname } = useLocation()

  return (
    <ul className="m-0 flex list-none flex-col gap-2 p-0">
      {experiences.map((experience) => {
        const available = experience.availability === 'available' && Boolean(experience.path)
        const current = experience.matches(pathname)
        return (
          <li
            key={experience.id}
            className="flex items-start gap-3 rounded-cards border border-line/80 px-3 py-2.5"
          >
            <span aria-hidden="true" className="mt-0.5 text-primary">
              {experienceIcon(experience.id)}
            </span>
            <span className="min-w-0 flex-1">
              <span className="block text-sm font-semibold">{experience.label}</span>
              <span className="mt-0.5 block text-xs leading-snug text-fg-muted">
                {experience.description}
              </span>
              <span
                className={cn(
                  'mt-1 block text-[0.6875rem] font-medium',
                  available ? 'text-success' : 'text-fg-muted',
                )}
              >
                {available ? 'Disponível' : 'Indisponível'}
              </span>
            </span>
            {available && experience.path ? (
              <button
                type="button"
                aria-current={current ? 'page' : undefined}
                className="brasea-halo-focus mt-0.5 shrink-0 rounded-full px-2 py-1 text-xs font-semibold text-primary"
                onClick={() => {
                  navigate(experience.path!)
                  onNavigate?.()
                }}
              >
                Abrir
              </button>
            ) : null}
            {!available && experience.path ? (
              <button
                type="button"
                className="brasea-halo-focus mt-0.5 shrink-0 rounded-full px-2 py-1 text-xs font-medium text-fg-muted"
                onClick={() => {
                  navigate(experience.path!)
                  onNavigate?.()
                }}
              >
                Ver aviso
              </button>
            ) : null}
          </li>
        )
      })}
    </ul>
  )
}
