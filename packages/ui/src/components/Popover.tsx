import { useEffect, useId, useRef, useState, type ReactNode } from 'react'

export function Popover({
  label,
  children,
  content,
}: {
  label: string
  children: ReactNode
  content: ReactNode
}) {
  const [open, setOpen] = useState(false)
  const id = useId()
  const rootRef = useRef<HTMLSpanElement>(null)

  useEffect(() => {
    if (!open) return
    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setOpen(false)
    }
    const onPointer = (event: MouseEvent) => {
      if (!rootRef.current?.contains(event.target as Node)) setOpen(false)
    }
    document.addEventListener('keydown', onKey)
    document.addEventListener('mousedown', onPointer)
    return () => {
      document.removeEventListener('keydown', onKey)
      document.removeEventListener('mousedown', onPointer)
    }
  }, [open])

  return (
    <span ref={rootRef} className="relative inline-flex">
      <button
        type="button"
        aria-expanded={open}
        aria-controls={id}
        className="brasea-halo-focus rounded-full"
        onClick={() => setOpen((value) => !value)}
      >
        {children}
      </button>
      {open ? (
        <div
          id={id}
          role="dialog"
          aria-label={label}
          className="brasea-card absolute top-[calc(100%+0.5rem)] left-0 z-[var(--brasea-z-overlay)] min-w-56 p-4 text-sm"
        >
          {content}
        </div>
      ) : null}
    </span>
  )
}
