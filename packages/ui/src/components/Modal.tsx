import { useEffect, useId, useRef, type ReactNode, type RefObject } from 'react'
import { createPortal } from 'react-dom'
import { X } from 'lucide-react'
import { cn } from '../cn.ts'
import { IconButton } from './IconButton.tsx'

export type ModalSize = 'sm' | 'md' | 'lg' | 'xl'

const widths: Record<ModalSize, string> = {
  sm: 'w-[min(var(--brasea-modal-sm),calc(100vw-2rem))]',
  md: 'w-[min(var(--brasea-modal-md),calc(100vw-2rem))]',
  lg: 'w-[min(var(--brasea-modal-lg),calc(100vw-2rem))]',
  xl: 'w-[min(var(--brasea-modal-xl),calc(100vw-2rem))]',
}

const FOCUSABLE =
  'a[href], button:not([disabled]), textarea:not([disabled]), input:not([disabled]), select:not([disabled]), [tabindex]:not([tabindex="-1"])'

export interface ModalProps {
  open: boolean
  onClose: () => void
  title: string
  description?: string
  size?: ModalSize
  /** Quando falso, Escape e o clique no scrim não fecham. */
  dismissible?: boolean
  /** Foco inicial. Sem isto, o primeiro controle do diálogo recebe o foco. */
  initialFocusRef?: RefObject<HTMLElement | null>
  children: ReactNode
  footer?: ReactNode
}

/**
 * Diálogo centralizado na viewport, em portal. Prende o foco, bloqueia a rolagem do fundo
 * e devolve o foco ao elemento que abriu.
 */
export function Modal({
  open,
  onClose,
  title,
  description,
  size = 'md',
  dismissible = true,
  initialFocusRef,
  children,
  footer,
}: ModalProps) {
  const titleId = useId()
  const descriptionId = useId()
  const panelRef = useRef<HTMLDivElement>(null)
  const previouslyFocused = useRef<HTMLElement | null>(null)
  const onCloseRef = useRef(onClose)
  const initialFocusRefRef = useRef(initialFocusRef)

  useEffect(() => {
    onCloseRef.current = onClose
    initialFocusRefRef.current = initialFocusRef
  })

  useEffect(() => {
    if (!open) return
    previouslyFocused.current = document.activeElement as HTMLElement | null
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'

    const root = panelRef.current
    const focusable = () =>
      root
        ? [...root.querySelectorAll<HTMLElement>(FOCUSABLE)].filter((el) => el.tabIndex !== -1)
        : []
    const preferred = initialFocusRefRef.current?.current
    if (preferred) preferred.focus()
    else {
      const initial = focusable()
      ;(initial[0] ?? root)?.focus()
    }

    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && dismissible) {
        event.preventDefault()
        onCloseRef.current()
        return
      }
      if (event.key !== 'Tab' || !root) return
      const items = focusable()
      if (items.length === 0) {
        event.preventDefault()
        root.focus()
        return
      }
      const first = items[0]!
      const last = items[items.length - 1]!
      if (event.shiftKey && document.activeElement === first) {
        event.preventDefault()
        last.focus()
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault()
        first.focus()
      }
    }
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('keydown', onKey)
      document.body.style.overflow = previousOverflow
      previouslyFocused.current?.focus()
    }
  }, [open, dismissible])

  if (!open || typeof document === 'undefined') return null

  return createPortal(
    <div className="fixed inset-0 z-[var(--brasea-z-modal)] flex items-center justify-center p-4">
      <button
        type="button"
        tabIndex={-1}
        aria-label="Fechar diálogo"
        className="brasea-overlay-in absolute inset-0 bg-carvao/50"
        onClick={dismissible ? onClose : undefined}
      />
      <div
        ref={panelRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        aria-describedby={description ? descriptionId : undefined}
        tabIndex={-1}
        data-size={size}
        className={cn(
          'brasea-modal-in relative flex max-h-[min(40rem,calc(100dvh-2rem))] flex-col rounded-panels bg-surface text-fg shadow-[0_24px_48px_-24px_color-mix(in_srgb,var(--brasea-color-carvao)_45%,transparent)] outline-none',
          widths[size],
        )}
      >
        <header className="flex items-start gap-4 border-b border-line px-6 py-4">
          <div className="min-w-0 flex-1">
            <h2 id={titleId} className="m-0 text-lg font-semibold tracking-[-0.02em]">
              {title}
            </h2>
            {description ? (
              <p id={descriptionId} className="m-0 mt-1 text-sm text-fg-muted">
                {description}
              </p>
            ) : null}
          </div>
          {dismissible ? (
            <IconButton label="Fechar" variant="ghost" icon={<X size={18} />} onClick={onClose} />
          ) : null}
        </header>
        <div className="min-h-0 flex-1 overflow-y-auto px-6 py-5">{children}</div>
        {footer ? (
          <footer className="flex flex-wrap items-center justify-end gap-3 border-t border-line px-6 py-4">
            {footer}
          </footer>
        ) : null}
      </div>
    </div>,
    document.body,
  )
}
