import type { HTMLAttributes } from 'react'
import { cn } from '../cn.ts'

/** Reserva de espaço enquanto o conteúdo não chegou. Sem animação contínua. */
export function Skeleton({ className, ...props }: HTMLAttributes<HTMLDivElement>) {
  return (
    <div aria-hidden="true" className={cn('rounded-cards bg-elevated', className)} {...props} />
  )
}
