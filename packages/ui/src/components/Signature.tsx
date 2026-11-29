import type { ReactNode } from 'react'
import { MetricCard, type MetricCardProps } from './Card.tsx'
import { cn } from '../cn.ts'

/** Indicador de assinatura: o mesmo MetricCard na variante editorial. */
export function SignatureMetric(props: Omit<MetricCardProps, 'signature'>) {
  return <MetricCard signature {...props} />
}

export function StockPulse({
  name,
  amount,
  level,
}: {
  name: string
  amount: string
  level: number
}) {
  const tone = level < 40 ? 'bg-danger' : level < 80 ? 'bg-warning' : 'bg-success'
  return (
    <div className="flex flex-col gap-2">
      <div className="flex items-baseline justify-between gap-3 text-[0.8125rem]">
        <span className="font-medium">{name}</span>
        <span className="text-fg-muted [font-variant-numeric:tabular-nums]">
          {amount} · {level}%
        </span>
      </div>
      <div
        role="img"
        aria-label={`${name}: ${level}% do nível acompanhado`}
        className="h-2 overflow-hidden rounded-full bg-elevated"
      >
        <div className={cn('h-full rounded-full', tone)} style={{ width: `${level}%` }} />
      </div>
    </div>
  )
}

export function OperationalTicket({
  id,
  items,
  status,
  time,
}: {
  id: string
  items: string
  status: ReactNode
  time?: string
}) {
  return (
    <div className="flex items-center gap-3 rounded-cards bg-elevated/45 px-3.5 py-2.5">
      <span className="w-12 shrink-0 text-[0.8125rem] font-semibold [font-variant-numeric:tabular-nums]">
        {id}
      </span>
      <span className="min-w-0 flex-1 truncate text-[0.8125rem] text-fg-muted">{items}</span>
      {status}
      {time ? <span className="shrink-0 text-xs text-fg-muted">{time}</span> : null}
    </div>
  )
}

export function BloomSurface({
  title,
  subtitle,
  mark,
  children,
  action,
}: {
  title: string
  subtitle?: string
  mark?: ReactNode
  children: ReactNode
  action?: ReactNode
}) {
  return (
    <section className="brasea-card relative flex flex-col gap-4 overflow-hidden p-6">
      <header className="flex items-center gap-3">
        {mark}
        <div className="flex-1">
          <h2 className="m-0 text-base font-semibold">{title}</h2>
          {subtitle ? <p className="m-0 text-[0.8125rem] text-fg-muted">{subtitle}</p> : null}
        </div>
      </header>
      {children}
      {action}
    </section>
  )
}

export function InsightCard({
  title,
  text,
  icon,
}: {
  title: string
  text: string
  icon?: ReactNode
}) {
  return (
    <article className="flex items-center gap-3.5 rounded-panels border border-line/70 p-3.5 text-left">
      {icon ? (
        <span
          aria-hidden="true"
          className="grid size-10 shrink-0 place-items-center rounded-cards bg-primary/10 text-primary"
        >
          {icon}
        </span>
      ) : null}
      <span>
        <span className="block text-[0.875rem] font-semibold">{title}</span>
        <span className="mt-0.5 block text-[0.8125rem] leading-snug text-fg-muted">{text}</span>
      </span>
    </article>
  )
}
