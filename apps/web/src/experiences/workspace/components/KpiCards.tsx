import type { CSSProperties, ReactNode } from 'react'
import { ArrowDownRight, ArrowUpRight, Clock, Receipt, Tag, Wallet } from 'lucide-react'
import { cn } from '@brasea/ui'
import { smoothPath, toPoints } from '../chart.ts'
import { kpis, type Kpi } from '../data.ts'

const ICONS: Record<string, ReactNode> = {
  faturamento: <Wallet size={18} strokeWidth={1.75} />,
  pedidos: <Receipt size={18} strokeWidth={1.75} />,
  ticket: <Tag size={18} strokeWidth={1.75} />,
  preparo: <Clock size={18} strokeWidth={1.75} />,
}

function Sparkline({ values, tone }: { values: number[]; tone: 'hero' | 'default' }) {
  const width = 96
  const height = 34
  const min = Math.min(...values)
  const max = Math.max(...values)
  const points = toPoints(values, { width, height: height - 6 }, { min, max })
  const path = smoothPath(points.map((p) => ({ x: p.x, y: p.y + 3 })))
  return (
    <svg
      aria-hidden="true"
      focusable="false"
      viewBox={`0 0 ${width} ${height}`}
      className="h-8 w-24 shrink-0 overflow-visible"
    >
      <path
        d={path}
        pathLength={1}
        fill="none"
        strokeWidth={2}
        strokeLinecap="round"
        className={cn('ws-draw', tone === 'hero' ? 'stroke-creme' : 'stroke-primary')}
      />
    </svg>
  )
}

function KpiCard({ kpi, index }: { kpi: Kpi; index: number }) {
  const hero = index === 0
  const Arrow = kpi.trend === 'up' ? ArrowUpRight : ArrowDownRight
  return (
    <article
      className={cn('ws-card ws-lift ws-rise flex flex-col gap-4 p-5', hero && 'ws-kpi-hero')}
      style={{ '--ws-i': index + 1 } as CSSProperties}
    >
      <div className="flex items-center gap-2.5">
        <span
          aria-hidden="true"
          className={cn(
            'grid size-9 place-items-center rounded-cards',
            hero ? 'bg-creme/18 text-on-primary' : 'bg-primary/10 text-primary',
          )}
        >
          {ICONS[kpi.id]}
        </span>
        <h2
          className={cn(
            'm-0 text-[0.8125rem] font-medium',
            hero ? 'text-on-primary/90' : 'text-fg-muted',
          )}
        >
          {kpi.label}
        </h2>
      </div>
      <p className="m-0 text-[1.75rem] leading-none font-semibold tracking-[-0.03em] whitespace-nowrap [font-variant-numeric:tabular-nums]">
        {kpi.value}
      </p>
      <div className="flex items-center justify-between gap-3">
        <p
          className={cn(
            'm-0 inline-flex w-fit items-center gap-1 rounded-full px-2 py-0.5 text-xs font-semibold',
            hero ? 'bg-creme/20 text-on-primary' : 'bg-success/12 text-success',
          )}
        >
          <Arrow aria-hidden="true" size={13} strokeWidth={2.25} />
          <span>
            <span className="sr-only">{kpi.trend === 'up' ? 'Alta de ' : 'Queda de '}</span>
            {kpi.delta}
          </span>
        </p>
        <Sparkline values={kpi.spark} tone={hero ? 'hero' : 'default'} />
      </div>
    </article>
  )
}

export function KpiCards() {
  return (
    <section
      aria-label="Indicadores principais"
      className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4"
    >
      {kpis.map((kpi, index) => (
        <KpiCard key={kpi.id} kpi={kpi} index={index} />
      ))}
    </section>
  )
}
