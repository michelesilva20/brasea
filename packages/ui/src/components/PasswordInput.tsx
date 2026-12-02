import { forwardRef, useState } from 'react'
import { Eye, EyeOff } from 'lucide-react'
import { IconButton } from './IconButton.tsx'
import { Input, type InputProps } from './Input.tsx'

export type PasswordInputProps = Omit<InputProps, 'type' | 'trailing'> & {
  showLabel?: string
  hideLabel?: string
}

/**
 * Campo de senha com alternância de visibilidade. O mesmo `<input>` troca de `type`,
 * preservando o valor digitado. O botão expõe `aria-pressed` e nome acessível.
 */
export const PasswordInput = forwardRef<HTMLInputElement, PasswordInputProps>(
  function PasswordInput(
    {
      showLabel = 'Mostrar senha',
      hideLabel = 'Ocultar senha',
      autoComplete = 'current-password',
      ...props
    },
    ref,
  ) {
    const [visible, setVisible] = useState(false)
    return (
      <Input
        ref={ref}
        type={visible ? 'text' : 'password'}
        autoComplete={autoComplete}
        autoCapitalize="none"
        spellCheck={false}
        trailing={
          <IconButton
            label={visible ? hideLabel : showLabel}
            aria-pressed={visible}
            disabled={props.disabled}
            icon={
              visible ? (
                <EyeOff size={18} strokeWidth={1.75} />
              ) : (
                <Eye size={18} strokeWidth={1.75} />
              )
            }
            onClick={() => setVisible((current) => !current)}
            className="text-fg-muted hover:bg-transparent hover:text-fg"
          />
        }
        {...props}
      />
    )
  },
)
