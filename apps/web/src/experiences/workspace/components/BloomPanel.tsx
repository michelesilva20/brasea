import type { CSSProperties, ReactNode } from 'react'
import { ArrowRight, Boxes, CalendarClock, Sparkles, TrendingUp } from 'lucide-react'
import { insights } from '../data.ts'
import { BloomMark, PetalShape } from './BloomMark.tsx'

const ICONS: Record<(typeof insights)[number]['icon'], ReactNode> = {
  trend: <TrendingUp size={18} strokeWidth={1.75} />,
  stock: <Boxes size={18} strokeWidth={1.75} />,
  calendar: <CalendarClock size={18} strokeWidth={1.75} />,
}

/** Insights do Bloom (L1–L3: observar, analisar, recomendar). Texto de exemplo, sem IA real. */
export function BloomPanel() {
  return (
    <section
      aria-labelledby="ws-bloom-title"
      className="ws-card ws-rise relative isolate flex flex-col gap-5 overflow-hidden p-6"
      style={{ '--ws-i': 6 } as CSSProperties}
    >
      <PetalShape
        rotation={90}
        className="pointer-events-none absolute -top-8 -right-6 -z-10 size-36 text-terracota/20"
      />
      <PetalShape
        rotation={180}
        className="pointer-events-none absolute top-8 -right-16 -z-10 size-28 text-brasa/10"
      />

      <header className="flex items-center gap-3">
        <span className="grid size-11 place-items-center rounded-cards bg-primary/10">
          <BloomMark size={26} />
        </span>
        <div className="flex-1">
          <h2 id="ws-bloom-title" className="m-0 text-base font-semibold tracking-[-0.01em]">
            Bloom
          </h2>
          <p className="m-0 text-[0.8125rem] text-fg-muted">Insights para sua operação</p>
        </div>
        <span className="rounded-full bg-primary/10 px-3 py-1 text-xs font-semibold text-primary">
          3 novos
        </span>
      </header>

      <ul className="m-0 flex list-none flex-col gap-2.5 p-0">
        {insights.map((item) => (
          <li key={item.id}>
            <button
              type="button"
              aria-disabled="true"
              title="Detalhes indisponíveis nesta pré-visualização"
              className="brasea-halo-focus group flex w-full cursor-default items-center gap-3.5 rounded-panels border border-line/70 bg-surface/80 p-3.5 text-left backdrop-blur transition-[border-color,transform,box-shadow] duration-200 hover:-translate-y-px hover:border-primary/35 hover:shadow-[0_14px_26px_-18px_var(--brasea-color-primary)] motion-reduce:transition-none motion-reduce:hover:translate-y-0"
            >
              <span
                aria-hidden="true"
                className="grid size-10 shrink-0 place-items-center rounded-cards bg-primary/10 text-primary"
              >
                {ICONS[item.icon]}
              </span>
              <span className="flex-1">
                <span className="block text-[0.875rem] font-semibold">{item.title}</span>
                <span className="mt-0.5 block text-[0.8125rem] leading-snug text-fg-muted">
                  {item.text}
                </span>
              </span>
              <ArrowRight
                aria-hidden="true"
                size={16}
                className="text-fg-muted transition-transform duration-200 group-hover:translate-x-0.5 group-hover:text-primary motion-reduce:transition-none"
              />
            </button>
          </li>
        ))}
      </ul>

      <button
        type="button"
        aria-disabled="true"
        title="Bloom indisponível nesta pré-visualização"
        className="brasea-cta brasea-halo-focus mt-auto inline-flex min-h-12 cursor-default items-center justify-center gap-2 rounded-full bg-primary px-6 text-[0.875rem] font-semibold text-on-primary shadow-[0_16px_28px_-16px_var(--brasea-color-primary)]"
      >
        Explorar no Bloom
        <Sparkles aria-hidden="true" size={16} />
      </button>
      <p className="m-0 text-center text-xs text-fg-muted">
        Recomendações dependem de aprovação humana.
      </p>
    </section>
  )
}
