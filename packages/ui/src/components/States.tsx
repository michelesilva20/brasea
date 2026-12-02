import type { ReactNode } from 'react'
import { CircleAlert, Inbox } from 'lucide-react'
import { Button } from './Button.tsx'
import { iconSize } from '../icons.ts'

export function EmptyState({
  title,
  description,
  action,
}: {
  title: string
  description?: string
  action?: ReactNode
}) {
  return (
    <div className="flex flex-col items-center gap-3 px-6 py-10 text-center">
      <Inbox aria-hidden="true" size={iconSize.xl} className="text-fg-muted" strokeWidth={1.5} />
      <div>
        <p className="m-0 text-base font-semibold">{title}</p>
        {description ? <p className="m-0 mt-1 text-sm text-fg-muted">{description}</p> : null}
      </div>
      {action}
    </div>
  )
}

export function ErrorState({
  title,
  description,
  onRetry,
}: {
  title: string
  description?: string
  onRetry?: () => void
}) {
  return (
    <div className="flex flex-col items-center gap-3 px-6 py-10 text-center" role="alert">
      <CircleAlert
        aria-hidden="true"
        size={iconSize.xl}
        className="text-danger"
        strokeWidth={1.5}
      />
      <div>
        <p className="m-0 text-base font-semibold">{title}</p>
        {description ? <p className="m-0 mt-1 text-sm text-fg-muted">{description}</p> : null}
      </div>
      {onRetry ? (
        <Button variant="outline" onClick={onRetry}>
          Tentar de novo
        </Button>
      ) : null}
    </div>
  )
}
