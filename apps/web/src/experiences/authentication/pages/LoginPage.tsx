import { Link, Navigate } from 'react-router'
import { Heading, Text } from '@brasea/ui'
import { Reveal } from '../components/Reveal.tsx'
import { SecureAccessLink } from '../components/SecureAccessLink.tsx'
import { useFocusHeading } from '../hooks/useFocusHeading.ts'
import { usePageTitle } from '../hooks/usePageTitle.ts'
import { LOGIN_START } from '../session.ts'
import { useSession } from '../useSession.ts'

export function LoginPage() {
  usePageTitle('Acessar')
  const headingRef = useFocusHeading<HTMLHeadingElement>()
  const session = useSession()
  if (session.status === 'authenticated') return <Navigate to="/app/workspace" replace />
  return (
    <div className="flex flex-col gap-8">
      <div className="flex flex-col gap-2">
        <Reveal delay={0.34}>
          <Text variant="overline">BRASEA / Acesso</Text>
        </Reveal>
        <Reveal delay={0.385}>
          <Heading as="h1" size="title" ref={headingRef} tabIndex={-1} className="outline-none">
            Bom ter você aqui.
          </Heading>
        </Reveal>
        <Reveal delay={0.43}>
          <Text variant="lead">Entre no seu espaço de trabalho.</Text>
        </Reveal>
      </div>
      <div className="flex flex-col gap-4" data-testid="access-entry">
        <SecureAccessLink href={LOGIN_START}>Acessar com segurança</SecureAccessLink>
        <Text variant="small">A senha é informada somente na página segura da BRASEA.</Text>
        <Link
          to="/forgot-password"
          className="brasea-halo-focus inline-flex min-h-11 items-center rounded-full px-1 text-[0.8125rem] font-medium text-primary"
        >
          <span className="brasea-link-draw">Esqueci minha senha</span>
        </Link>
      </div>
      <Reveal delay={0.655}>
        <Text variant="small" className="text-center">
          Seu espaço de trabalho BRASEA.
        </Text>
      </Reveal>
    </div>
  )
}
