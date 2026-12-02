import type { CSSProperties, ReactNode } from 'react'
import { Clock, Receipt, Tag, Wallet } from 'lucide-react'
import { MetricCard, cn } from '@brasea/ui'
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
  return (
    <MetricCard
      className="ws-rise"
      style={{ '--ws-i': index + 1 } as CSSProperties}
      signature={hero}
      icon={ICONS[kpi.id]}
      label={kpi.label}
      value={kpi.value}
      delta={kpi.delta}
      trend={kpi.trend}
      sparkline={<Sparkline values={kpi.spark} tone={hero ? 'hero' : 'default'} />}
    />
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
