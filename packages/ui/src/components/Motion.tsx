import { useEffect, useState, type ReactNode } from 'react'
import { cn } from '../cn.ts'

function reduced() {
  return (
    typeof window !== 'undefined' && window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
  )
}

export function MotionReveal({
  children,
  delay = 0,
  className,
}: {
  children: ReactNode
  delay?: number
  className?: string
}) {
  return (
    <div className={cn('brasea-rise-in', className)} style={{ animationDelay: `${delay}ms` }}>
      {children}
    </div>
  )
}

export function Stagger({ children, className }: { children: ReactNode[]; className?: string }) {
  return (
    <div className={className}>
      {children.map((child, index) => (
        <MotionReveal key={index} delay={index * 70}>
          {child}
        </MotionReveal>
      ))}
    </div>
  )
}

export function Expand({ open, children }: { open: boolean; children: ReactNode }) {
  return <Collapse open={open}>{children}</Collapse>
}

export function Collapse({ open, children }: { open: boolean; children: ReactNode }) {
  return (
    <div
      className={cn(
        'grid transition-[grid-template-rows] duration-[var(--brasea-duration-dropdown)] ease-[var(--brasea-easing-standard)] motion-reduce:transition-none',
        open ? 'grid-rows-[1fr]' : 'grid-rows-[0fr]',
      )}
    >
      <div className="overflow-hidden">{children}</div>
    </div>
  )
}

export function Fade({ children, className }: { children: ReactNode; className?: string }) {
  return <div className={cn('brasea-overlay-in', className)}>{children}</div>
}

export function Slide({ children, className }: { children: ReactNode; className?: string }) {
  return <div className={cn('brasea-modal-in', className)}>{children}</div>
}

export function ChartReveal({ children }: { children: ReactNode }) {
  return <div className="brasea-chart-reveal">{children}</div>
}

export function BloomMotion({ children }: { children: ReactNode }) {
  return <div className="brasea-brand-in">{children}</div>
}

export function MicroFeedback({
  children,
  className,
}: {
  children: ReactNode
  className?: string
}) {
  return (
    <span
      className={cn(
        'inline-flex transition-transform duration-[var(--brasea-duration-micro)] active:scale-[0.98] motion-reduce:transform-none',
        className,
      )}
    >
      {children}
    </span>
  )
}

/** Contagem até o valor informado. Com movimento reduzido, mostra o valor final. */
export function CountUp({
  value,
  format = (current) => String(Math.round(current)),
}: {
  value: number
  format?: (value: number) => string
}) {
  const calm = reduced()
  const [shown, setShown] = useState(value)
  if (calm && shown !== value) setShown(value)
  useEffect(() => {
    if (calm) return
    const start = performance.now()
    let frame = 0
    const tick = (now: number) => {
      const progress = Math.min(1, (now - start) / 500)
      setShown(value * progress)
      if (progress < 1) frame = requestAnimationFrame(tick)
    }
    frame = requestAnimationFrame(tick)
    return () => cancelAnimationFrame(frame)
  }, [value, calm])
  return <span>{format(shown)}</span>
}
