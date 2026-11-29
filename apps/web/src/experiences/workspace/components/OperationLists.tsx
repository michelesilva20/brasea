import type { CSSProperties } from 'react'
import { ArrowRight, CheckCircle2, ChefHat, Bike } from 'lucide-react'
import { cn } from '@brasea/ui'
import { criticalStock, orders, topProducts } from '../data.ts'

const STATUS = {
  preparo: { label: 'Em preparo', icon: ChefHat, className: 'bg-warning/15 text-warning' },
  pronto: { label: 'Pronto', icon: CheckCircle2, className: 'bg-success/15 text-success' },
  entrega: { label: 'A caminho', icon: Bike, className: 'bg-info/15 text-info' },
} as const

function CardHeader({
  id,
  title,
  meta,
  link,
}: {
  id: string
  title: string
  meta?: string
  link: string
}) {
  return (
    <header className="flex items-center justify-between gap-3">
      <h2
        id={id}
        className="m-0 flex items-center gap-2 text-base font-semibold tracking-[-0.01em]"
      >
        {title}
        {meta ? (
          <span className="rounded-full bg-primary/10 px-2.5 py-0.5 text-xs font-semibold text-primary">
            {meta}
          </span>
        ) : null}
      </h2>
      <button
        type="button"
        aria-disabled="true"
        title="Indisponível nesta pré-visualização"
        className="brasea-halo-focus inline-flex cursor-default items-center gap-1 rounded-full px-2 py-1 text-[0.8125rem] font-medium text-primary"
      >
        {link}
        <ArrowRight aria-hidden="true" size={14} />
      </button>
    </header>
  )
}

export function OrdersInProgress() {
  return (
    <section
      aria-labelledby="ws-orders-title"
      className="ws-card ws-rise flex flex-col gap-4 p-6"
      style={{ '--ws-i': 7 } as CSSProperties}
    >
      <CardHeader id="ws-orders-title" title="Pedidos em andamento" meta="12" link="Ver todos" />
      <ul className="m-0 flex list-none flex-col gap-2 p-0">
        {orders.map((order) => {
          const status = STATUS[order.status]
          const Icon = status.icon
          return (
            <li
              key={order.id}
              className="flex items-center gap-3 rounded-cards bg-elevated/45 px-3.5 py-2.5"
            >
              <span className="w-12 shrink-0 text-[0.8125rem] font-semibold [font-variant-numeric:tabular-nums]">
                {order.id}
              </span>
              <span className="min-w-0 flex-1 truncate text-[0.8125rem] text-fg-muted">
                {order.items}
              </span>
              <span
                className={cn(
                  'inline-flex shrink-0 items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold',
                  status.className,
                )}
              >
                <Icon aria-hidden="true" size={13} />
                {status.label}
              </span>
              <span className="hidden w-16 shrink-0 text-right text-xs text-fg-muted 2xl:block">
                {order.time}
              </span>
            </li>
          )
        })}
      </ul>
    </section>
  )
}

export function CriticalStock() {
  return (
    <section
      aria-labelledby="ws-stock-title"
      className="ws-card ws-rise flex flex-col gap-4 p-6"
      style={{ '--ws-i': 8 } as CSSProperties}
    >
      <CardHeader id="ws-stock-title" title="Estoque em atenção" meta="2" link="Ver estoque" />
      <ul className="m-0 flex list-none flex-col gap-4 p-0">
        {criticalStock.map((item) => {
          const tone = item.level < 40 ? 'bg-danger' : item.level < 80 ? 'bg-warning' : 'bg-success'
          return (
            <li key={item.name} className="flex flex-col gap-2">
              <div className="flex items-baseline justify-between gap-3 text-[0.8125rem]">
                <span className="font-medium">{item.name}</span>
                <span className="text-fg-muted [font-variant-numeric:tabular-nums]">
                  {item.amount} · {item.level}%
                </span>
              </div>
              <div
                role="img"
                aria-label={`${item.name}: ${item.level}% do nível mínimo definido`}
                className="h-2 overflow-hidden rounded-full bg-elevated"
              >
                <div
                  className={cn('ws-grow h-full rounded-full', tone)}
                  style={{ width: `${item.level}%` }}
                />
              </div>
            </li>
          )
        })}
      </ul>
    </section>
  )
}

export function TopProducts() {
  return (
    <section
      aria-labelledby="ws-top-title"
      className="ws-card ws-rise flex flex-col gap-4 p-6"
      style={{ '--ws-i': 9 } as CSSProperties}
    >
      <CardHeader id="ws-top-title" title="Mais vendidos" link="Ver todos" />
      <ol className="m-0 flex list-none flex-col gap-3 p-0">
        {topProducts.map((product, index) => (
          <li key={product.name} className="flex items-center gap-3.5">
            <span
              aria-hidden="true"
              className="grid size-9 shrink-0 place-items-center rounded-full bg-primary/10 text-[0.8125rem] font-semibold text-primary"
            >
              {index + 1}
            </span>
            <div className="min-w-0 flex-1">
              <p className="m-0 truncate text-[0.875rem] font-medium">{product.name}</p>
              <p className="m-0 text-xs text-fg-muted">{product.orders} pedidos</p>
            </div>
            <div className="flex w-24 flex-col items-end gap-1.5">
              <span className="text-[0.8125rem] font-semibold [font-variant-numeric:tabular-nums]">
                {product.revenue}
              </span>
              <div
                aria-hidden="true"
                className="h-1.5 w-full overflow-hidden rounded-full bg-elevated"
              >
                <div
                  className="ws-grow h-full rounded-full bg-primary"
                  style={{ width: `${product.share * 3}%` }}
                />
              </div>
            </div>
          </li>
        ))}
      </ol>
    </section>
  )
}
