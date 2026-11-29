import { useState } from 'react'
import { Link } from 'react-router'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { ArrowRight } from 'lucide-react'
import { Alert, Button, Input, PasswordInput } from '@brasea/ui'
import { useDemoDelay } from '../hooks/useDemoDelay.ts'
import { loginSchema, type LoginValues } from '../schemas/auth.ts'
import { Reveal } from './Reveal.tsx'

type Status = 'idle' | 'processing' | 'unavailable'

/**
 * Formulário de login (somente interface). Valida campos, não envia credenciais a nenhum
 * serviço, não persiste nem registra a senha e não cria sessão. A integração real será
 * feita por Keycloak/OIDC (Authorization Code + PKCE) via BFF em missão futura.
 */
export function LoginForm() {
  const [status, setStatus] = useState<Status>('idle')
  const wait = useDemoDelay()
  const {
    register,
    handleSubmit,
    setValue,
    formState: { errors },
  } = useForm<LoginValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { email: '', password: '' },
    mode: 'onSubmit',
    reValidateMode: 'onChange',
  })

  const onValid = async () => {
    setStatus('processing')
    await wait()
    // A senha não é mantida após a tentativa demonstrativa.
    setValue('password', '')
    setStatus('unavailable')
  }

  return (
    <form
      noValidate
      aria-label="Acessar meu espaço"
      onSubmit={(event) => void handleSubmit(onValid)(event)}
      className="flex flex-col gap-6"
      data-testid="login-form"
    >
      <div className="flex flex-col gap-5">
        <Reveal delay={0.475}>
          <Input
            label="E-mail profissional"
            type="email"
            inputMode="email"
            autoComplete="username"
            autoCapitalize="none"
            spellCheck={false}
            placeholder="voce@empresa.com"
            required
            hideRequiredMarker
            errorMessage={errors.email?.message}
            {...register('email')}
          />
        </Reveal>
        <Reveal delay={0.52}>
          <PasswordInput
            label="Senha"
            placeholder="Sua senha"
            required
            hideRequiredMarker
            errorMessage={errors.password?.message}
            {...register('password')}
          />
        </Reveal>
        <Reveal delay={0.565} className="-mt-1 flex justify-end">
          <Link
            to="/forgot-password"
            className="inline-flex min-h-11 items-center rounded-compact text-[0.9375rem] font-medium text-primary underline-offset-4 hover:underline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-focus"
          >
            Esqueci minha senha
          </Link>
        </Reveal>
      </div>

      <Reveal delay={0.61} className="flex flex-col gap-4">
        <Button
          type="submit"
          size="lg"
          fullWidth
          loading={status === 'processing'}
          rightIcon={<ArrowRight size={20} />}
        >
          Acessar meu espaço
        </Button>
        {status === 'unavailable' ? (
          <Alert variant="info" title="Integração de acesso em preparação">
            A autenticação será disponibilizada na próxima etapa. Nenhuma credencial foi enviada,
            armazenada ou verificada.
          </Alert>
        ) : null}
      </Reveal>
    </form>
  )
}
