import type { HTMLAttributes, ReactNode } from 'react'
import { CircleAlert, CircleCheck, Info, TriangleAlert } from 'lucide-react'
import { cn } from '../cn.ts'

export type AlertVariant = 'info' | 'success' | 'warning' | 'error'

const config: Record<
  AlertVariant,
  { icon: typeof Info; tone: string; role: 'status' | 'alert'; name: string }
> = {
  info: { icon: Info, tone: 'border-info text-info', role: 'status', name: 'Informação' },
  success: {
    icon: CircleCheck,
    tone: 'border-success text-success',
    role: 'status',
    name: 'Sucesso',
  },
  warning: {
    icon: TriangleAlert,
    tone: 'border-warning text-warning',
    role: 'status',
    name: 'Atenção',
  },
  error: { icon: CircleAlert, tone: 'border-danger text-danger', role: 'alert', name: 'Erro' },
}

export interface AlertProps extends Omit<HTMLAttributes<HTMLDivElement>, 'title'> {
  variant?: AlertVariant
  title?: ReactNode
  children?: ReactNode
}

/**
 * Alerta com ícone, nome do tipo (para leitores de tela) e texto. A cor nunca é o único
 * indicador do estado. `error` usa role="alert"; os demais, role="status".
 */
export function Alert({ variant = 'info', title, children, className, ...props }: AlertProps) {
  const { icon: Icon, tone, role, name } = config[variant]
  return (
    <div
      role={role}
      data-variant={variant}
      className={cn(
        'brasea-reveal flex items-start gap-3 rounded-cards border-l-4 bg-elevated px-4 py-3 text-fg',
        tone.split(' ')[0],
        className,
      )}
      {...props}
    >
      <Icon aria-hidden="true" size={20} className={cn('mt-0.5 shrink-0', tone.split(' ')[1])} />
      <div className="flex min-w-0 flex-col gap-1 text-sm leading-relaxed">
        <span className="sr-only">{name}: </span>
        {title ? <p className="m-0 font-bold">{title}</p> : null}
        {children ? <div className="text-fg">{children}</div> : null}
      </div>
    </div>
  )
}
