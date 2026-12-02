import { type Ref } from 'react'
import { Heading, Text } from '@brasea/ui'
import { Reveal } from './Reveal.tsx'

export interface AuthenticationIntroProps {
  overline?: string
  title: string
  description: string
  headingRef: Ref<HTMLHeadingElement>
}

/**
 * Bloco editorial acima do formulário: overline com traço Terracota, título e descrição.
 * Sem cartão; o ritmo é mais apertado que um stack de widgets.
 */
export function AuthenticationIntro({
  overline = 'BRASEA / Acesso',
  title,
  description,
  headingRef,
}: AuthenticationIntroProps) {
  return (
    <header className="flex flex-col gap-2">
      <Reveal delay={0.34}>
        <div className="flex items-center gap-3">
          <Text as="p" variant="overline">
            {overline}
          </Text>
          <span aria-hidden="true" className="h-px w-11 bg-primary" />
        </div>
      </Reveal>
      <Reveal delay={0.385}>
        <Heading as="h1" size="title" ref={headingRef} tabIndex={-1} className="outline-none">
          {title}
        </Heading>
      </Reveal>
      <Reveal delay={0.43}>
        <Text variant="lead">{description}</Text>
      </Reveal>
    </header>
  )
}
