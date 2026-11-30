import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { rememberDestination } from '../catalog.ts'

export function QuickAction({
  to,
  experienceId,
  children,
}: {
  to: string
  experienceId: string
  children: ReactNode
}) {
  return (
    <Link
      to={to}
      onClick={() => rememberDestination(experienceId)}
      className="brasea-halo-focus inline-flex min-h-11 items-center rounded-full border border-line bg-surface px-4 text-sm font-medium text-fg no-underline"
    >
      {children}
    </Link>
  )
}
