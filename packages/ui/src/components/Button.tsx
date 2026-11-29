import { forwardRef, type ButtonHTMLAttributes, type MouseEvent, type ReactNode } from 'react'
import { cn } from '../cn.ts'
import { Spinner } from './Spinner.tsx'

export type ButtonVariant = 'primary' | 'secondary' | 'outline' | 'ghost' | 'destructive'
export type ButtonSize = 'md' | 'lg'

export interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant
  size?: ButtonSize
  /** Mantém a largura e a altura do botão; o rótulo continua acessível. */
  loading?: boolean
  leftIcon?: ReactNode
  rightIcon?: ReactNode
  fullWidth?: boolean
}

const variants: Record<ButtonVariant, string> = {
  primary:
    'bg-primary text-on-primary border-transparent hover:bg-primary-hover active:bg-primary-active',
  secondary: 'bg-elevated text-fg border-transparent hover:bg-line active:bg-line-control/30',
  outline: 'bg-transparent text-fg border-line-control hover:bg-elevated active:bg-line',
  ghost: 'bg-transparent text-fg border-transparent hover:bg-elevated active:bg-line',
  destructive: 'bg-danger text-canvas border-transparent hover:brightness-95 active:brightness-90',
}

const sizes: Record<ButtonSize, string> = {
  md: 'min-h-[var(--brasea-button-height-md)] px-5 text-[0.9375rem] font-semibold',
  lg: 'min-h-14 px-7 text-[0.9375rem] font-semibold tracking-[-0.02em]',
}

/**
 * Botão BRASEA. Estados: default, hover, focus-visible, active, disabled e loading.
 * Em `loading` o botão permanece focável (aria-disabled) e ignora cliques, sem deslocar o layout.
 */
export const Button = forwardRef<HTMLButtonElement, ButtonProps>(function Button(
  {
    variant = 'primary',
    size = 'md',
    loading = false,
    leftIcon,
    rightIcon,
    fullWidth,
    className,
    disabled,
    type = 'button',
    onClick,
    children,
    ...props
  },
  ref,
) {
  const handleClick = (event: MouseEvent<HTMLButtonElement>) => {
    if (loading) {
      event.preventDefault()
      return
    }
    onClick?.(event)
  }

  return (
    <button
      ref={ref}
      type={type}
      disabled={disabled}
      aria-busy={loading || undefined}
      aria-disabled={loading || undefined}
      data-loading={loading || undefined}
      onClick={handleClick}
      className={cn(
        'brasea-cta group relative inline-flex items-center justify-center gap-2.5 rounded-full border',
        'select-none whitespace-nowrap',
        'shadow-[inset_0_1px_0_color-mix(in_srgb,white_22%,transparent)]',
        'transition-[background-color,border-color,color,transform,filter,box-shadow] duration-[var(--brasea-duration-hover)] ease-[var(--brasea-easing-standard)]',
        'enabled:hover:brightness-[1.06] enabled:active:scale-[0.985]',
        'data-[loading]:hover:brightness-100',
        'motion-reduce:transition-none motion-reduce:active:scale-100 motion-reduce:hover:brightness-100',
        'disabled:cursor-not-allowed disabled:border-transparent disabled:bg-disabled-bg disabled:text-disabled-fg disabled:opacity-[var(--brasea-opacity-disabled)] disabled:active:scale-100',
        loading && 'cursor-progress',
        variants[variant],
        sizes[size],
        fullWidth && 'w-full',
        className,
      )}
      {...props}
    >
      <span
        className={cn(
          'inline-flex items-center justify-center gap-2 transition-opacity duration-[var(--brasea-duration-hover)]',
          loading && 'opacity-0',
        )}
      >
        {leftIcon ? (
          <span aria-hidden="true" className="inline-flex">
            {leftIcon}
          </span>
        ) : null}
        {children}
        {rightIcon ? (
          <span
            aria-hidden="true"
            className="inline-flex transition-transform duration-[var(--brasea-duration-hover)] ease-[var(--brasea-easing-standard)] group-enabled:group-hover:translate-x-[3px] motion-reduce:transition-none motion-reduce:group-hover:translate-x-0"
          >
            {rightIcon}
          </span>
        ) : null}
      </span>
      {loading ? (
        <span className="absolute inset-0 inline-flex items-center justify-center">
          <Spinner />
        </span>
      ) : null}
    </button>
  )
})
