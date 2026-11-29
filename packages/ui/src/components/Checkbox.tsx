import { forwardRef, useId, type InputHTMLAttributes, type ReactNode } from 'react'
import { Check } from 'lucide-react'
import { cn } from '../cn.ts'

export interface CheckboxProps extends Omit<
  InputHTMLAttributes<HTMLInputElement>,
  'type' | 'size'
> {
  label: ReactNode
  helperText?: string
}

/**
 * Caixa de seleção nativa (teclado, leitores de tela e formulários) com aparência BRASEA.
 * Estados: default, hover, focus-visible, checked, disabled.
 */
export const Checkbox = forwardRef<HTMLInputElement, CheckboxProps>(function Checkbox(
  { label, helperText, className, id, ...props },
  ref,
) {
  const generated = useId()
  const inputId = id ?? `checkbox-${generated}`
  const helperId = `${inputId}-helper`
  return (
    <div className={cn('flex flex-col gap-1', className)}>
      <label
        htmlFor={inputId}
        className="group inline-flex min-h-[var(--brasea-icon-button-size)] cursor-pointer items-center gap-3 text-base text-fg has-[:disabled]:cursor-not-allowed has-[:disabled]:opacity-[var(--brasea-opacity-disabled)]"
      >
        <span className="relative inline-flex size-6 shrink-0 items-center justify-center">
          <input
            ref={ref}
            id={inputId}
            type="checkbox"
            aria-describedby={helperText ? helperId : undefined}
            className={cn(
              'peer size-6 cursor-[inherit] appearance-none rounded-compact border-2 border-line-control bg-surface',
              'transition-[background-color,border-color] duration-[var(--brasea-duration-hover)] motion-reduce:transition-none',
              'group-hover:border-fg-muted checked:border-primary checked:bg-primary',
              'focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-focus',
            )}
            {...props}
          />
          <Check
            aria-hidden="true"
            size={16}
            strokeWidth={3}
            className="pointer-events-none absolute text-on-primary opacity-0 transition-opacity duration-[var(--brasea-duration-feedback)] peer-checked:opacity-100"
          />
        </span>
        <span>{label}</span>
      </label>
      {helperText ? (
        <p id={helperId} className="ml-9 text-sm text-fg-muted">
          {helperText}
        </p>
      ) : null}
    </div>
  )
})
