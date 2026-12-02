import { Link } from 'react-router'
import { Heading, Text } from '@brasea/ui'
import { Reveal } from '../components/Reveal.tsx'
import { SecureAccessLink } from '../components/SecureAccessLink.tsx'
import { useFocusHeading } from '../hooks/useFocusHeading.ts'
import { usePageTitle } from '../hooks/usePageTitle.ts'
import { LOGIN_START } from '../session.ts'

export function ForgotPasswordPage() {
  usePageTitle('Recuperar acesso')
  const headingRef = useFocusHeading<HTMLHeadingElement>()
  return (
    <div className="flex flex-col gap-8">
      <div className="flex flex-col gap-2">
        <Reveal delay={0.34}>
          <Text variant="overline">BRASEA / Acesso</Text>
        </Reveal>
        <Reveal delay={0.385}>
          <Heading as="h1" size="title" ref={headingRef} tabIndex={-1} className="outline-none">
            Recupere seu acesso.
          </Heading>
        </Reveal>
        <Reveal delay={0.43}>
          <Text variant="lead">A recuperação continua na página segura da BRASEA.</Text>
        </Reveal>
      </div>
      <div className="flex flex-col gap-4">
        <SecureAccessLink href={LOGIN_START}>Continuar com segurança</SecureAccessLink>
        <Text variant="small">
          O e-mail não é coletado aqui. Na página seguinte, use Esqueci minha senha. Nenhum e-mail é
          enviado por esta tela.
        </Text>
        <Link
          to="/login"
          className="brasea-halo-focus inline-flex min-h-11 items-center rounded-full px-1 text-[0.8125rem] font-medium text-primary"
        >
          Voltar ao login
        </Link>
      </div>
    </div>
  )
}
