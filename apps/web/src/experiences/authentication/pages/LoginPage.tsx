import { Link, Navigate } from 'react-router'
import { Heading, Text } from '@brasea/ui'
import { Reveal } from '../components/Reveal.tsx'
import { SecureAccessLink } from '../components/SecureAccessLink.tsx'
import { useFocusHeading } from '../hooks/useFocusHeading.ts'
import { usePageTitle } from '../hooks/usePageTitle.ts'
import { LOGIN_START } from '../session.ts'
import { useSession } from '../useSession.ts'

export function LoginPage() {
  usePageTitle('Entrar', 'Entrar | BRASEA — Food Service OS')
  const headingRef = useFocusHeading<HTMLHeadingElement>()
  const session = useSession()
  if (session.status === 'authenticated') return <Navigate to="/app/workspace" replace />
  return (
    <div className="flex flex-col gap-8">
      <div className="flex flex-col gap-3">
        <Reveal delay={0.12}>
          <Text variant="overline" className="auth-kicker">
            Acesso à plataforma
          </Text>
        </Reveal>
        <Reveal delay={0.2}>
          <Heading
            as="h1"
            size="title"
            ref={headingRef}
            tabIndex={-1}
            className="auth-title outline-none"
          >
            Bem-vindo à sua operação.
          </Heading>
        </Reveal>
        <Reveal delay={0.26}>
          <Text variant="lead">Acesse sua conta BRASEA para continuar.</Text>
        </Reveal>
      </div>
      <div className="flex flex-col gap-2" data-testid="access-entry">
        <SecureAccessLink href={LOGIN_START}>Entrar na BRASEA</SecureAccessLink>
        <Link
          to="/forgot-password"
          className="brasea-halo-focus inline-flex min-h-11 items-center rounded-full px-1 text-[0.8125rem] font-medium text-primary"
        >
          <span className="brasea-link-draw">Esqueci minha senha</span>
        </Link>
      </div>
    </div>
  )
}
