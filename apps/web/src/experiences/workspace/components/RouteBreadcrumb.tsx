import { Link } from 'react-router'
import type { NavCrumb } from '../../../shared/navigation/registry.ts'

/** Trilha com navegação no roteador. O último item é a página atual. */
export function RouteBreadcrumb({ items }: { items: NavCrumb[] }) {
  return (
    <nav aria-label="Trilha">
      <ol className="m-0 flex list-none flex-wrap gap-2 p-0 text-sm text-fg-muted">
        {items.map((item, index) => {
          const current = index === items.length - 1
          return (
            <li key={`${item.label}-${index}`} className="flex items-center gap-2">
              {index > 0 ? <span aria-hidden="true">/</span> : null}
              {current || !item.to ? (
                <span
                  aria-current={current ? 'page' : undefined}
                  className={current ? 'font-medium text-fg' : undefined}
                >
                  {item.label}
                </span>
              ) : (
                <Link to={item.to} className="brasea-halo-focus rounded-full">
                  {item.label}
                </Link>
              )}
            </li>
          )
        })}
      </ol>
    </nav>
  )
}
