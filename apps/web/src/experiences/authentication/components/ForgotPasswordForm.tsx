import { useState } from 'react'
import { Link } from 'react-router'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { ArrowLeft } from 'lucide-react'
import { Alert, Button, Input } from '@brasea/ui'
import { useDemoDelay } from '../hooks/useDemoDelay.ts'
import { forgotPasswordSchema, type ForgotPasswordValues } from '../schemas/auth.ts'
import { Reveal } from './Reveal.tsx'

type Status = 'idle' | 'processing' | 'unavailable'

/**
 * Recuperação de acesso (somente interface). Estados: inicial, validação, processamento
 * demonstrativo e indisponibilidade da integração. Nenhum e-mail é enviado e o sucesso de
 * envio nunca é simulado.
 */
export function ForgotPasswordForm() {
  const [status, setStatus] = useState<Status>('idle')
  const wait = useDemoDelay()
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<ForgotPasswordValues>({
    resolver: zodResolver(forgotPasswordSchema),
    defaultValues: { email: '' },
    mode: 'onSubmit',
    reValidateMode: 'onChange',
  })

  const onValid = async () => {
    setStatus('processing')
    await wait()
    setStatus('unavailable')
  }

  return (
    <form
      noValidate
      aria-label="Recuperar acesso"
      onSubmit={(event) => void handleSubmit(onValid)(event)}
      className="flex flex-col gap-7"
      data-testid="forgot-form"
    >
      <Reveal delay={0.475} x={8}>
        <Input
          label="E-mail profissional"
          type="email"
          inputMode="email"
          autoComplete="email"
          autoCapitalize="none"
          spellCheck={false}
          placeholder="voce@empresa.com"
          required
          hideRequiredMarker
          errorMessage={errors.email?.message}
          {...register('email')}
        />
      </Reveal>

      <Reveal delay={0.52} className="flex flex-col gap-4">
        <Button type="submit" size="lg" fullWidth loading={status === 'processing'}>
          Recuperar acesso
        </Button>
        {status === 'unavailable' ? (
          <Alert variant="warning" title="Recuperação indisponível no momento">
            A integração de recuperação de acesso ainda não foi implementada. Nenhum e-mail foi
            enviado.
          </Alert>
        ) : null}
      </Reveal>

      <Reveal delay={0.565} className="flex justify-center">
        <Link
          to="/login"
          className="brasea-halo-focus group inline-flex min-h-11 items-center gap-2 rounded-full px-1 text-[0.8125rem] font-medium text-fg"
        >
          <ArrowLeft
            aria-hidden="true"
            size={18}
            className="transition-transform duration-[var(--brasea-duration-hover)] ease-[var(--brasea-easing-standard)] group-hover:-translate-x-[3px] motion-reduce:transition-none motion-reduce:group-hover:translate-x-0"
          />
          <span className="brasea-link-draw">Voltar ao login</span>
        </Link>
      </Reveal>
    </form>
  )
}
