import { useId, type ReactNode } from 'react'
import { CircleAlert } from 'lucide-react'
import { cn } from '../cn.ts'

export interface FieldControlProps {
  id: string
  'aria-describedby': string | undefined
  'aria-invalid': true | undefined
  'aria-required': true | undefined
}

export interface FormFieldProps {
  label: string
  /** Id do controle. Gerado automaticamente quando omitido. */
  id?: string
  helperText?: string
  errorMessage?: string | undefined
  required?: boolean
  /** Oculta o asterisco visual; a obrigatoriedade continua exposta por `aria-required`. */
  hideRequiredMarker?: boolean
  /** Exibe o indicador visual "(opcional)" quando o campo não é obrigatório. */
  showOptional?: boolean
  /**
   * `above`: rótulo empilhado (campos genéricos).
   * `inside`: rótulo renderizado pelo controle (campos flutuantes).
   */
  layout?: 'above' | 'inside'
  className?: string
  children: (control: FieldControlProps) => ReactNode
}

/**
 * Composição padronizada: label + controle + texto de apoio + mensagem de erro.
 * Associa semanticamente label (for/id), ajuda e erro (aria-describedby) e sinaliza erro
 * com ícone e texto, não apenas com cor. A região de erro é `aria-live="polite"`.
 */
export function FormField({
  label,
  id,
  helperText,
  errorMessage,
  required,
  hideRequiredMarker,
  showOptional,
  layout = 'above',
  className,
  children,
}: FormFieldProps) {
  const generated = useId()
  const controlId = id ?? `field-${generated}`
  const helperId = `${controlId}-helper`
  const errorId = `${controlId}-error`
  const describedBy =
    [helperText ? helperId : null, errorMessage ? errorId : null].filter(Boolean).join(' ') ||
    undefined

  return (
    <div className={cn('group/field flex flex-col gap-2', className)}>
      {layout === 'above' ? (
        <label
          htmlFor={controlId}
          className={cn(
            'text-sm font-medium text-fg',
            'transition-colors duration-[var(--brasea-duration-hover)] ease-[var(--brasea-easing-standard)] motion-reduce:transition-none',
            errorMessage ? 'text-danger' : 'group-focus-within/field:text-primary',
          )}
        >
          {label}
          {required && !hideRequiredMarker ? (
            <span aria-hidden="true" className="ml-1 text-danger">
              *
            </span>
          ) : null}
          {showOptional && !required ? (
            <span className="ml-2 font-normal text-fg-muted">(opcional)</span>
          ) : null}
        </label>
      ) : null}
      {children({
        id: controlId,
        'aria-describedby': describedBy,
        'aria-invalid': errorMessage ? true : undefined,
        'aria-required': required ? true : undefined,
      })}
      {helperText ? (
        <p id={helperId} className="text-sm text-fg-muted">
          {helperText}
        </p>
      ) : null}
      <div aria-live="polite">
        {errorMessage ? (
          <p
            id={errorId}
            className="brasea-reveal flex items-start gap-2 text-sm font-medium text-danger"
          >
            <CircleAlert aria-hidden="true" size={16} className="mt-0.5 shrink-0" />
            <span>{errorMessage}</span>
          </p>
        ) : null}
      </div>
    </div>
  )
}
