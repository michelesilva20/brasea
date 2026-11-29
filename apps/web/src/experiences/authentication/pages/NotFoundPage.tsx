import { Link } from 'react-router'
import { Heading, Text } from '@brasea/ui'
import { useFocusHeading } from '../hooks/useFocusHeading.ts'
import { usePageTitle } from '../hooks/usePageTitle.ts'

export function NotFoundPage() {
  usePageTitle('Página não encontrada')
  const headingRef = useFocusHeading<HTMLHeadingElement>()
  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-col gap-3">
        <Text variant="overline">BRASEA / Erro 404</Text>
        <Heading as="h1" size="title" ref={headingRef} tabIndex={-1} className="outline-none">
          Página não encontrada.
        </Heading>
        <Text variant="lead">O endereço informado não existe nesta aplicação.</Text>
      </div>
      <Link
        to="/login"
        className="inline-flex min-h-11 items-center text-sm font-semibold text-primary underline underline-offset-4 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-focus"
      >
        Ir para o login
      </Link>
    </div>
  )
}
