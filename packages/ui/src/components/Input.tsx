import { forwardRef, type InputHTMLAttributes, type ReactNode } from 'react'
import { cn } from '../cn.ts'
import { FormField } from './FormField.tsx'

export interface InputProps extends Omit<InputHTMLAttributes<HTMLInputElement>, 'size'> {
  label: string
  helperText?: string
  errorMessage?: string | undefined
  /** Ícone auxiliar decorativo à esquerda. */
  leadingIcon?: ReactNode
  /** Elemento interativo à direita (por exemplo, alternar visibilidade). */
  trailing?: ReactNode
  showOptional?: boolean
  /** Oculta o asterisco visual (a obrigatoriedade segue em `aria-required`). */
  hideRequiredMarker?: boolean
  containerClassName?: string
}

/**
 * Campo de texto com label, texto de apoio e erro. Estados: default, hover, focus, filled,
 * error, disabled e read-only. A borda do controle usa `border-control` (contraste >= 3:1).
 */
export const Input = forwardRef<HTMLInputElement, InputProps>(function Input(
  {
    label,
    helperText,
    errorMessage,
    leadingIcon,
    trailing,
    showOptional,
    hideRequiredMarker,
    containerClassName,
    className,
    id,
    required,
    disabled,
    readOnly,
    ...props
  },
  ref,
) {
  const invalid = Boolean(errorMessage)
  return (
    <FormField
      label={label}
      id={id}
      helperText={helperText}
      errorMessage={errorMessage}
      required={required}
      hideRequiredMarker={hideRequiredMarker}
      showOptional={showOptional}
      className={containerClassName}
    >
      {(control) => (
        <div
          className={cn(
            'flex min-h-[var(--brasea-input-height)] items-center gap-2 rounded-controls border px-5',
            'transition-[border-color,background-color,box-shadow] duration-[var(--brasea-duration-hover)] ease-[var(--brasea-easing-standard)] motion-reduce:transition-none',
            'has-[input:focus-visible]:outline-2 has-[input:focus-visible]:outline-offset-2 has-[input:focus-visible]:outline-focus',
            invalid
              ? 'border-danger bg-surface'
              : 'border-line-control bg-surface hover:border-fg-muted has-[input:focus]:border-focus has-[input:not(:placeholder-shown)]:border-fg-muted',
            readOnly && 'bg-elevated',
            disabled &&
              'cursor-not-allowed border-line bg-disabled-bg opacity-[var(--brasea-opacity-disabled)] hover:border-line',
          )}
          data-invalid={invalid || undefined}
        >
          {leadingIcon ? (
            <span aria-hidden="true" className="inline-flex text-fg-muted">
              {leadingIcon}
            </span>
          ) : null}
          <input
            ref={ref}
            id={control.id}
            aria-describedby={control['aria-describedby']}
            aria-invalid={control['aria-invalid']}
            aria-required={control['aria-required']}
            required={required}
            disabled={disabled}
            readOnly={readOnly}
            className={cn(
              'h-full min-h-[calc(var(--brasea-input-height)-2px)] w-full min-w-0 flex-1 bg-transparent text-base text-fg',
              'placeholder:text-fg-muted focus:outline-none disabled:cursor-not-allowed read-only:cursor-default',
              className,
            )}
            {...props}
          />
          {trailing ? <span className="-mr-2 inline-flex">{trailing}</span> : null}
        </div>
      )}
    </FormField>
  )
})
