import { useId, useState, type CSSProperties } from 'react'
import { cn } from '@brasea/ui'
import { niceDomain, smoothPath, toPoints } from '../chart.ts'
import { WEEK_DAYS, chartSeries, type ChartMetric } from '../data.ts'

const VIEW = { width: 720, height: 350 }
const PAD = { left: 56, right: 24, top: 36, bottom: 40 }
const PLOT = {
  width: VIEW.width - PAD.left - PAD.right,
  height: VIEW.height - PAD.top - PAD.bottom,
}

const metrics = Object.keys(chartSeries) as ChartMetric[]

function compact(value: number, metric: ChartMetric) {
  if (metric === 'faturamento') return value === 0 ? '0' : `${Math.round(value / 1000)} mil`
  return String(Math.round(value))
}

/** Gráfico de linha em SVG (sem dependência externa), com troca de métrica e leitura por ponto. */
export function SalesChart() {
  const [metric, setMetric] = useState<ChartMetric>('faturamento')
  const [active, setActive] = useState(WEEK_DAYS.length - 1)
  const gradientId = useId()
  const series = chartSeries[metric]

  const all = [...series.values, ...series.previous]
  const domain = niceDomain(all, 4)
  const points = toPoints(series.values, PLOT, domain)
  const prevPoints = toPoints(series.previous, PLOT, domain)
  const line = smoothPath(points)
  const area = `${line} L${PLOT.width} ${PLOT.height} L0 ${PLOT.height} Z`
  const current = points[active]!
  const ticks = Array.from({ length: 5 }, (_, i) => i * domain.step)
  const tooltip = series.format(series.values[active]!)
  const tooltipWidth = Math.max(84, tooltip.length * 8 + 28)
  const tooltipX = Math.min(Math.max(current.x - tooltipWidth / 2, 0), PLOT.width - tooltipWidth)

  return (
    <section
      aria-labelledby="ws-sales-title"
      className="ws-card ws-rise flex flex-col gap-5 p-6"
      style={{ '--ws-i': 5 } as CSSProperties}
    >
      <header className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 id="ws-sales-title" className="m-0 text-base font-semibold tracking-[-0.01em]">
            Desempenho da semana
          </h2>
          <p className="m-0 mt-0.5 text-[0.8125rem] text-fg-muted">Comparado ao período anterior</p>
        </div>
        <div
          role="group"
          aria-label="Métrica do gráfico"
          className="flex rounded-full bg-elevated/70 p-1"
        >
          {metrics.map((key) => (
            <button
              key={key}
              type="button"
              aria-pressed={metric === key}
              onClick={() => setMetric(key)}
              className={cn(
                'brasea-halo-focus min-h-9 rounded-full px-4 text-[0.8125rem] font-medium transition-colors motion-reduce:transition-none',
                metric === key
                  ? 'bg-surface text-primary shadow-[0_6px_14px_-8px_color-mix(in_srgb,var(--brasea-color-carvao)_45%,transparent)]'
                  : 'text-fg-muted hover:text-fg',
              )}
            >
              {chartSeries[key].label}
            </button>
          ))}
        </div>
      </header>

      <div className="relative">
        <svg
          role="img"
          aria-label={`${series.label} nos últimos 7 dias: de ${series.format(series.values[0]!)} a ${series.format(series.values.at(-1)!)}.`}
          viewBox={`0 0 ${VIEW.width} ${VIEW.height}`}
          className="h-auto w-full overflow-visible"
        >
          <defs>
            <linearGradient id={gradientId} x1="0" x2="0" y1="0" y2="1">
              <stop offset="0%" stopColor="var(--brasea-color-primary)" stopOpacity="0.28" />
              <stop offset="100%" stopColor="var(--brasea-color-primary)" stopOpacity="0" />
            </linearGradient>
          </defs>
          <g transform={`translate(${PAD.left} ${PAD.top})`}>
            {ticks.map((tick) => {
              const y = PLOT.height - (tick / domain.max) * PLOT.height
              return (
                <g key={tick}>
                  <line
                    x1={0}
                    x2={PLOT.width}
                    y1={y}
                    y2={y}
                    className="stroke-line"
                    strokeDasharray="3 6"
                    strokeWidth={1}
                  />
                  <text x={-14} y={y + 4} textAnchor="end" className="fill-fg-muted text-[12px]">
                    {compact(tick, metric)}
                  </text>
                </g>
              )
            })}

            <path
              d={smoothPath(prevPoints)}
              fill="none"
              strokeWidth={2}
              strokeDasharray="2 7"
              strokeLinecap="round"
              className="stroke-fg-muted/55"
            />
            <path
              key={`${metric}-area`}
              d={area}
              fill={`url(#${gradientId})`}
              className="ws-fade"
            />
            <path
              key={`${metric}-line`}
              d={line}
              pathLength={1}
              fill="none"
              strokeWidth={3}
              strokeLinecap="round"
              className="ws-draw stroke-primary"
            />

            {/* Guia vertical e ponto ativo */}
            <line
              x1={current.x}
              x2={current.x}
              y1={current.y}
              y2={PLOT.height}
              className="stroke-primary/35"
              strokeDasharray="3 5"
            />
            <g transform={`translate(${current.x} ${current.y})`}>
              <circle r={9} className="fill-primary/18" />
              <circle r={5} className="fill-surface stroke-primary" strokeWidth={3} />
            </g>

            {/* Rótulo do ponto ativo */}
            <g transform={`translate(${tooltipX} ${Math.max(current.y - 52, -PAD.top + 4)})`}>
              <rect width={tooltipWidth} height={34} rx={12} className="fill-primary" />
              <text
                x={tooltipWidth / 2}
                y={22}
                textAnchor="middle"
                className="fill-on-primary text-[13px] font-semibold"
              >
                {tooltip}
              </text>
            </g>

            {WEEK_DAYS.map((day, index) => (
              <text
                key={day}
                x={points[index]!.x}
                y={PLOT.height + 28}
                textAnchor="middle"
                className={cn(
                  'text-[12px]',
                  index === active ? 'fill-primary font-semibold' : 'fill-fg-muted',
                )}
              >
                {day}
              </text>
            ))}

            {/* Alvos de interação por dia */}
            {points.map((point, index) => (
              <rect
                key={WEEK_DAYS[index]}
                x={point.x - PLOT.width / (WEEK_DAYS.length - 1) / 2}
                y={-PAD.top}
                width={PLOT.width / (WEEK_DAYS.length - 1)}
                height={VIEW.height}
                fill="transparent"
                onPointerEnter={() => setActive(index)}
              />
            ))}
          </g>
        </svg>
      </div>

      <table className="sr-only">
        <caption>{series.label} por dia</caption>
        <thead>
          <tr>
            <th scope="col">Dia</th>
            <th scope="col">Período atual</th>
            <th scope="col">Período anterior</th>
          </tr>
        </thead>
        <tbody>
          {WEEK_DAYS.map((day, index) => (
            <tr key={day}>
              <th scope="row">{day}</th>
              <td>{series.format(series.values[index]!)}</td>
              <td>{series.format(series.previous[index]!)}</td>
            </tr>
          ))}
        </tbody>
      </table>

      <footer className="flex items-center gap-5 text-xs text-fg-muted">
        <span className="inline-flex items-center gap-2">
          <span aria-hidden="true" className="h-0.5 w-5 rounded-full bg-primary" />
          Este período
        </span>
        <span className="inline-flex items-center gap-2">
          <span
            aria-hidden="true"
            className="h-0.5 w-5 rounded-full bg-[repeating-linear-gradient(90deg,var(--brasea-color-text-secondary)_0_3px,transparent_3px_8px)]"
          />
          Período anterior
        </span>
      </footer>
    </section>
  )
}
