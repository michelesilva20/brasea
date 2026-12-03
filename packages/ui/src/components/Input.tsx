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
 * Campo suave com rótulo flutuante. Estados: default, hover, focus, filled, error,
 * disabled e read-only. A borda usa `border-control` (contraste não textual ≥ 3:1).
 * O foco é um halo, sem o retângulo offset de outline.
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
    placeholder,
    ...props
  },
  ref,
) {
  const invalid = Boolean(errorMessage)
  const hint = placeholder && placeholder.trim().length > 0 ? placeholder : ' '
  return (
    <FormField
      label={label}
      id={id}
      helperText={helperText}
      errorMessage={errorMessage}
      required={required}
      hideRequiredMarker={hideRequiredMarker}
      showOptional={showOptional}
      layout="inside"
      className={containerClassName}
    >
      {(control) => (
        <div
          className={cn(
            'brasea-field',
            readOnly && 'bg-elevated',
            disabled && 'cursor-not-allowed opacity-[var(--brasea-opacity-disabled)]',
          )}
          data-invalid={invalid || undefined}
          data-trailing={trailing ? true : undefined}
          data-leading={leadingIcon ? true : undefined}
        >
          {leadingIcon ? (
            <span aria-hidden="true" className="relative z-[1] mr-3 inline-flex text-fg-muted">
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
            placeholder={hint}
            className={cn(
              disabled && 'cursor-not-allowed',
              readOnly && 'cursor-default',
              className,
            )}
            {...props}
          />
          <label htmlFor={control.id} className="brasea-float-label">
            {label}
          </label>
          {trailing ? <span className="relative z-[1] -mr-2 inline-flex">{trailing}</span> : null}
        </div>
      )}
    </FormField>
  )
})
