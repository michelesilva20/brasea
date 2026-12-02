import {
  forwardRef,
  type ReactNode,
  type SelectHTMLAttributes,
  type TextareaHTMLAttributes,
} from 'react'
import { Search } from 'lucide-react'
import { cn } from '../cn.ts'
import { FormField } from './FormField.tsx'
import { Input, type InputProps } from './Input.tsx'
import { iconSize } from '../icons.ts'

const controlClass =
  'min-h-12 w-full rounded-panels border border-line-control bg-surface px-4 py-3 text-[0.9375rem] text-fg outline-none transition-[border-color,box-shadow] focus-visible:border-primary focus-visible:shadow-[0_0_0_4px_color-mix(in_srgb,var(--brasea-color-primary)_18%,transparent)] disabled:cursor-not-allowed disabled:opacity-[var(--brasea-opacity-disabled)] aria-[invalid=true]:border-danger'

export interface TextareaProps extends TextareaHTMLAttributes<HTMLTextAreaElement> {
  label: string
  helperText?: string
  errorMessage?: string
  showOptional?: boolean
}

export const Textarea = forwardRef<HTMLTextAreaElement, TextareaProps>(function Textarea(
  { label, helperText, errorMessage, showOptional, required, id, className, ...props },
  ref,
) {
  return (
    <FormField
      label={label}
      id={id}
      helperText={helperText}
      errorMessage={errorMessage}
      required={required}
      showOptional={showOptional}
    >
      {(control) => (
        <textarea
          ref={ref}
          {...control}
          required={required}
          className={cn(controlClass, 'min-h-28 resize-y', className)}
          {...props}
        />
      )}
    </FormField>
  )
})

export interface SelectProps extends SelectHTMLAttributes<HTMLSelectElement> {
  label: string
  helperText?: string
  errorMessage?: string
  showOptional?: boolean
  children: ReactNode
}

export const Select = forwardRef<HTMLSelectElement, SelectProps>(function Select(
  { label, helperText, errorMessage, showOptional, required, id, className, children, ...props },
  ref,
) {
  return (
    <FormField
      label={label}
      id={id}
      helperText={helperText}
      errorMessage={errorMessage}
      required={required}
      showOptional={showOptional}
    >
      {(control) => (
        <select
          ref={ref}
          {...control}
          required={required}
          className={cn(controlClass, className)}
          {...props}
        >
          {children}
        </select>
      )}
    </FormField>
  )
})

export function Switch({
  label,
  checked,
  onCheckedChange,
  disabled,
}: {
  label: string
  checked: boolean
  onCheckedChange: (checked: boolean) => void
  disabled?: boolean
}) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      disabled={disabled}
      onClick={() => onCheckedChange(!checked)}
      className="brasea-halo-focus inline-flex min-h-11 items-center gap-3 rounded-full text-left text-sm font-medium disabled:opacity-[var(--brasea-opacity-disabled)]"
    >
      <span
        aria-hidden="true"
        className={cn(
          'relative h-6 w-11 rounded-full transition-colors motion-reduce:transition-none',
          checked ? 'bg-primary' : 'bg-line-control',
        )}
      >
        <span
          className={cn(
            'absolute top-0.5 left-0.5 size-5 rounded-full bg-surface transition-transform motion-reduce:transition-none',
            checked && 'translate-x-5',
          )}
        />
      </span>
      {label}
    </button>
  )
}

export const SearchInput = forwardRef<HTMLInputElement, Omit<InputProps, 'leadingIcon' | 'type'>>(
  function SearchInput(props, ref) {
    return (
      <Input
        ref={ref}
        type="search"
        leadingIcon={<Search size={iconSize.sm} strokeWidth={1.75} />}
        {...props}
      />
    )
  },
)
