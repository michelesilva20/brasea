import { useEffect, useId, useRef, type ReactNode } from 'react'
import { cn } from '@brasea/ui'

/** Painel ancorado ao controle que o abre. Escape e clique fora fecham. */
export function AnchoredPanel({
  label,
  open,
  onClose,
  trigger,
  children,
}: {
  label: string
  open: boolean
  onClose: () => void
  trigger: ReactNode
  children: ReactNode
}) {
  const id = useId()
  const rootRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!open) return
    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') onClose()
    }
    const onPointer = (event: MouseEvent) => {
      if (!rootRef.current?.contains(event.target as Node)) onClose()
    }
    document.addEventListener('keydown', onKey)
    document.addEventListener('mousedown', onPointer)
    return () => {
      document.removeEventListener('keydown', onKey)
      document.removeEventListener('mousedown', onPointer)
    }
  }, [open, onClose])

  return (
    <div ref={rootRef} className="relative">
      {trigger}
      {open ? (
        <div
          id={id}
          role="dialog"
          aria-label={label}
          className={cn(
            'brasea-card absolute top-[calc(100%+0.5rem)] right-0 z-[var(--brasea-z-overlay)] max-h-[min(32rem,70dvh)] w-[min(22rem,calc(100vw-2rem))] overflow-y-auto p-4',
          )}
        >
          {children}
        </div>
      ) : null}
    </div>
  )
}
