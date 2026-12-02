import type { HTMLAttributes, ReactNode } from 'react'
import { cn } from '../cn.ts'

export type BadgeTone = 'neutral' | 'brand' | 'success' | 'warning' | 'danger' | 'info'

const tones: Record<BadgeTone, string> = {
  neutral: 'bg-elevated text-fg-muted',
  brand: 'bg-primary/10 text-primary dark:bg-primary dark:text-on-primary',
  success: 'bg-success/15 text-success',
  warning: 'bg-warning/15 text-warning',
  danger: 'bg-danger/12 text-danger',
  info: 'bg-info/15 text-info',
}

export function Badge({
  tone = 'neutral',
  className,
  ...props
}: HTMLAttributes<HTMLSpanElement> & { tone?: BadgeTone }) {
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-semibold',
        tones[tone],
        className,
      )}
      {...props}
    />
  )
}

const statusLabels = {
  preparo: 'Em preparo',
  pronto: 'Pronto',
  entrega: 'A caminho',
  atencao: 'Atenção',
  neutro: 'Neutro',
} as const

export type StatusName = keyof typeof statusLabels

const statusTones: Record<StatusName, BadgeTone> = {
  preparo: 'warning',
  pronto: 'success',
  entrega: 'info',
  atencao: 'danger',
  neutro: 'neutral',
}

/** Estado operacional com texto, não só cor. */
export function StatusBadge({
  status,
  icon,
  children,
}: {
  status: StatusName
  icon?: ReactNode
  children?: ReactNode
}) {
  return (
    <Badge tone={statusTones[status]}>
      {icon ? <span aria-hidden="true">{icon}</span> : null}
      {children ?? statusLabels[status]}
    </Badge>
  )
}
