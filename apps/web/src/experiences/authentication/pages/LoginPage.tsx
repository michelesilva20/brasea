import { Heading, Text } from '@brasea/ui'
import { LoginForm } from '../components/LoginForm.tsx'
import { Reveal } from '../components/Reveal.tsx'
import { useFocusHeading } from '../hooks/useFocusHeading.ts'
import { usePageTitle } from '../hooks/usePageTitle.ts'

export function LoginPage() {
  usePageTitle('Acessar')
  const headingRef = useFocusHeading<HTMLHeadingElement>()
  return (
    <div className="flex flex-col gap-[clamp(1.5rem,3.5vh,2rem)]">
      <div className="flex flex-col gap-3">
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
      <LoginForm />
      <Reveal delay={0.655}>
        <Text variant="small" className="text-center">
          Seu espaço de trabalho BRASEA.
        </Text>
      </Reveal>
    </div>
  )
}
