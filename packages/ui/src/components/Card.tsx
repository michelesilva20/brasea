import type { CSSProperties, HTMLAttributes, ReactNode } from 'react'
import { ArrowDownRight, ArrowUpRight } from 'lucide-react'
import { cn } from '../cn.ts'
import { Skeleton } from './Skeleton.tsx'

export type CardVariant =
  'default' | 'elevated' | 'interactive' | 'signature' | 'informational' | 'operational'

const variants: Record<CardVariant, string> = {
  default: 'brasea-card',
  elevated:
    'brasea-card shadow-[0_24px_40px_-24px_color-mix(in_srgb,var(--brasea-color-carvao)_28%,transparent)]',
  interactive: 'brasea-card brasea-card-interactive',
  signature: 'brasea-card brasea-card-interactive brasea-card-signature',
  informational: 'brasea-card brasea-card-muted',
  operational: 'brasea-card',
}

export interface CardProps extends HTMLAttributes<HTMLElement> {
  variant?: CardVariant
  as?: 'section' | 'article' | 'div'
}

/** Superfície compartilhada. O visual repete o cartão aprovado da plataforma. */
export function Card({ variant = 'default', as: Tag = 'section', className, ...props }: CardProps) {
  return <Tag className={cn(variants[variant], className)} {...props} />
}

export function CardHeader({ className, ...props }: HTMLAttributes<HTMLElement>) {
  return (
    <header
      className={cn('flex items-center justify-between gap-3 px-6 pt-6', className)}
      {...props}
    />
  )
}

export function CardContent({ className, ...props }: HTMLAttributes<HTMLDivElement>) {
  return <div className={cn('px-6 py-4', className)} {...props} />
}

export function CardFooter({ className, ...props }: HTMLAttributes<HTMLElement>) {
  return (
    <footer
      className={cn('flex items-center justify-end gap-3 px-6 pt-2 pb-6', className)}
      {...props}
    />
  )
}

export function SectionCard({
  title,
  action,
  children,
  className,
}: {
  title: string
  action?: ReactNode
  children: ReactNode
  className?: string
}) {
  return (
    <Card className={cn('flex flex-col gap-4 p-6', className)}>
      <header className="flex items-center justify-between gap-3">
        <h2 className="m-0 text-base font-semibold tracking-[-0.01em]">{title}</h2>
        {action}
      </header>
      {children}
    </Card>
  )
}

export interface MetricCardProps {
  icon?: ReactNode
  label: string
  value?: string
  unit?: string
  delta?: string
  trend?: 'up' | 'down'
  sparkline?: ReactNode
  signature?: boolean
  loading?: boolean
  empty?: boolean
  error?: string
  className?: string
  style?: CSSProperties
}

/** Indicador. Os números chegam por propriedade; o componente não inventa desempenho. */
export function MetricCard({
  icon,
  label,
  value,
  unit,
  delta,
  trend = 'up',
  sparkline,
  signature = false,
  loading = false,
  empty = false,
  error,
  className,
  style,
}: MetricCardProps) {
  const Arrow = trend === 'up' ? ArrowUpRight : ArrowDownRight
  return (
    <Card
      as="article"
      variant={signature ? 'signature' : 'interactive'}
      className={cn('flex flex-col gap-4 p-5', className)}
      style={style}
    >
      <div className="flex items-center gap-2.5">
        {icon ? (
          <span
            aria-hidden="true"
            className={cn(
              'grid size-9 place-items-center rounded-cards',
              signature ? 'bg-creme/18 text-on-primary' : 'bg-primary/10 text-primary',
            )}
          >
            {icon}
          </span>
        ) : null}
        <h2
          className={cn(
            'm-0 text-[0.8125rem] font-medium',
            signature ? 'text-on-primary/90' : 'text-fg-muted',
          )}
        >
          {label}
        </h2>
      </div>
      {loading ? (
        <Skeleton className="h-7 w-28" />
      ) : error ? (
        <p className="m-0 text-sm" role="alert">
          {error}
        </p>
      ) : empty ? (
        <p className={cn('m-0 text-sm', signature ? 'text-on-primary/80' : 'text-fg-muted')}>
          Sem dados neste período.
        </p>
      ) : (
        <>
          <p className="m-0 text-[1.75rem] leading-none font-semibold tracking-[-0.03em] whitespace-nowrap [font-variant-numeric:tabular-nums]">
            {value}
            {unit ? <span className="ml-1 text-base font-medium">{unit}</span> : null}
          </p>
          {delta || sparkline ? (
            <div className="flex items-center justify-between gap-3">
              {delta ? (
                <p
                  className={cn(
                    'm-0 inline-flex w-fit items-center gap-1 rounded-full px-2 py-0.5 text-xs font-semibold',
                    signature ? 'bg-creme/20 text-on-primary' : 'bg-success/12 text-success',
                  )}
                >
                  <Arrow aria-hidden="true" size={13} strokeWidth={2.25} />
                  <span>
                    <span className="sr-only">{trend === 'up' ? 'Alta de ' : 'Queda de '}</span>
                    {delta}
                  </span>
                </p>
              ) : (
                <span />
              )}
              {sparkline}
            </div>
          ) : null}
        </>
      )}
    </Card>
  )
}
