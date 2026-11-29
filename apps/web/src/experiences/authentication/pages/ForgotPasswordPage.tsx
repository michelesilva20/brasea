import { Heading, Text } from '@brasea/ui'
import { ForgotPasswordForm } from '../components/ForgotPasswordForm.tsx'
import { Reveal } from '../components/Reveal.tsx'
import { useFocusHeading } from '../hooks/useFocusHeading.ts'
import { usePageTitle } from '../hooks/usePageTitle.ts'

export function ForgotPasswordPage() {
  usePageTitle('Recuperar acesso')
  const headingRef = useFocusHeading<HTMLHeadingElement>()
  return (
    <div className="flex flex-col gap-[clamp(1.5rem,3.5vh,2rem)]">
      <div className="flex flex-col gap-3">
        <Reveal delay={0.34}>
          <Text variant="overline">BRASEA / Acesso</Text>
        </Reveal>
        <Reveal delay={0.385}>
          <Heading as="h1" size="title" ref={headingRef} tabIndex={-1} className="outline-none">
            Recupere seu acesso.
          </Heading>
        </Reveal>
        <Reveal delay={0.43}>
          <Text variant="lead">Informe o e-mail vinculado à sua conta BRASEA.</Text>
        </Reveal>
      </div>
      <ForgotPasswordForm />
    </div>
  )
}
