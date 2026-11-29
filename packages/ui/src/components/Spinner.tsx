import type { SVGAttributes } from 'react'
import { cn } from '../cn.ts'

export interface SpinnerProps extends Omit<SVGAttributes<SVGSVGElement>, 'children'> {
  /** Texto lido por tecnologias assistivas. Sem `label`, o spinner é decorativo. */
  label?: string
  size?: number
}

/**
 * Indicador de processamento. Com `prefers-reduced-motion`, o arco permanece estático
 * (a compreensão não depende da rotação).
 */
export function Spinner({ label, size = 20, className, ...props }: SpinnerProps) {
  const a11y = label ? { role: 'status', 'aria-label': label } : { 'aria-hidden': true as const }
  return (
    <svg
      viewBox="0 0 24 24"
      width={size}
      height={size}
      fill="none"
      className={cn('brasea-spin shrink-0', className)}
      {...a11y}
      {...props}
    >
      <circle cx="12" cy="12" r="9" stroke="currentColor" strokeOpacity="0.25" strokeWidth="3" />
      <path d="M21 12a9 9 0 0 0-9-9" stroke="currentColor" strokeWidth="3" strokeLinecap="round" />
    </svg>
  )
}
