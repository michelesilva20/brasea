import { forwardRef, type ButtonHTMLAttributes, type ReactNode } from 'react'
import { cn } from '../cn.ts'

export interface IconButtonProps extends Omit<
  ButtonHTMLAttributes<HTMLButtonElement>,
  'aria-label'
> {
  /** Nome acessível obrigatório (o botão não tem texto visível). */
  label: string
  icon: ReactNode
  /** `subtle`: borda discreta integrada ao canvas (ex.: controle de tema). */
  variant?: 'ghost' | 'outline' | 'subtle'
}

/** Botão compacto somente com ícone. Área de toque mínima de 44 px. */
export const IconButton = forwardRef<HTMLButtonElement, IconButtonProps>(function IconButton(
  { label, icon, variant = 'ghost', className, type = 'button', ...props },
  ref,
) {
  return (
    <button
      ref={ref}
      type={type}
      aria-label={label}
      className={cn(
        'brasea-halo-focus group inline-flex size-[var(--brasea-icon-button-size)] shrink-0 items-center justify-center rounded-full border text-fg',
        'transition-[background-color,border-color,color,transform] duration-[var(--brasea-duration-hover)] ease-[var(--brasea-easing-standard)]',
        'active:scale-95 motion-reduce:transition-none motion-reduce:active:scale-100',
        'disabled:cursor-not-allowed disabled:opacity-[var(--brasea-opacity-disabled)]',
        variant === 'outline' && 'border-line-control bg-transparent hover:bg-elevated',
        variant === 'subtle' && 'border-line bg-transparent hover:bg-elevated active:bg-line',
        variant === 'ghost' && 'border-transparent bg-transparent hover:bg-elevated active:bg-line',
        className,
      )}
      {...props}
    >
      <span
        aria-hidden="true"
        className="inline-flex transition-transform duration-[var(--brasea-duration-hover)] ease-[var(--brasea-easing-standard)] group-hover:scale-110 motion-reduce:transition-none motion-reduce:group-hover:scale-100"
      >
        {icon}
      </span>
    </button>
  )
})
