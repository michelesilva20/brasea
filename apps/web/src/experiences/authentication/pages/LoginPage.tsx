import { Heading, Text } from '@brasea/ui'
import { LoginForm } from '../components/LoginForm.tsx'
import { Reveal } from '../components/Reveal.tsx'
import { useFocusHeading } from '../hooks/useFocusHeading.ts'
import { usePageTitle } from '../hooks/usePageTitle.ts'

export function LoginPage() {
  usePageTitle('Acessar')
  const headingRef = useFocusHeading<HTMLHeadingElement>()
  return (
    <div className="flex flex-col gap-8">
      <div className="flex flex-col gap-3">
        <Reveal delay={0.36}>
          <Text variant="overline">BRASEA / Acesso</Text>
        </Reveal>
        <Reveal delay={0.42}>
          <Heading as="h1" size="h1" ref={headingRef} tabIndex={-1} className="outline-none">
            Bom ter você aqui.
          </Heading>
        </Reveal>
        <Reveal delay={0.48}>
          <Text variant="muted">Entre no seu espaço de trabalho.</Text>
        </Reveal>
      </div>
      <LoginForm />
      <Reveal delay={0.82}>
        <Text variant="caption" className="text-center">
          Seu espaço de trabalho BRASEA.
        </Text>
      </Reveal>
    </div>
  )
}
