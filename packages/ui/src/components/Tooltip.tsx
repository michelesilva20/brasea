import type { ReactNode } from 'react'
import { useId, useState } from 'react'

/** Dica no foco e no hover. O texto também fica disponível para leitores de tela. */
export function Tooltip({ label, children }: { label: string; children: ReactNode }) {
  const id = useId()
  const [open, setOpen] = useState(false)
  return (
    <span
      className="relative inline-flex"
      onMouseEnter={() => setOpen(true)}
      onMouseLeave={() => setOpen(false)}
      onFocus={() => setOpen(true)}
      onBlur={() => setOpen(false)}
    >
      <span aria-describedby={open ? id : undefined}>{children}</span>
      {open ? (
        <span
          id={id}
          role="tooltip"
          className="absolute bottom-[calc(100%+0.4rem)] left-1/2 z-[var(--brasea-z-toast)] -translate-x-1/2 rounded-cards bg-carvao px-2.5 py-1 text-xs font-medium whitespace-nowrap text-creme"
        >
          {label}
        </span>
      ) : null}
    </span>
  )
}
