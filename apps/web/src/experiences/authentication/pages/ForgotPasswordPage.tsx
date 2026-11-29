import { Heading, Text } from '@brasea/ui'
import { ForgotPasswordForm } from '../components/ForgotPasswordForm.tsx'
import { Reveal } from '../components/Reveal.tsx'
import { useFocusHeading } from '../hooks/useFocusHeading.ts'
import { usePageTitle } from '../hooks/usePageTitle.ts'

export function ForgotPasswordPage() {
  usePageTitle('Recuperar acesso')
  const headingRef = useFocusHeading<HTMLHeadingElement>()
  return (
    <div className="flex flex-col gap-8">
      <div className="flex flex-col gap-3">
        <Reveal delay={0.3}>
          <Text variant="overline">BRASEA / Acesso</Text>
        </Reveal>
        <Reveal delay={0.36}>
          <Heading as="h1" size="h1" ref={headingRef} tabIndex={-1} className="outline-none">
            Recupere seu acesso.
          </Heading>
        </Reveal>
        <Reveal delay={0.42}>
          <Text variant="muted">Informe o e-mail vinculado à sua conta BRASEA.</Text>
        </Reveal>
      </div>
      <ForgotPasswordForm />
    </div>
  )
}
