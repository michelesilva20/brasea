import { Heading, Text } from '@brasea/ui'
import { Link } from 'react-router'

export function AuthenticatedHomePage() {
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-3xl flex-col justify-center gap-8 px-6">
      <div className="flex flex-col gap-3">
        <Text variant="overline">BRASEA / Sessão</Text>
        <Heading as="h1" size="title">
          Sessão iniciada.
        </Heading>
        <Text>
          O contexto empresarial ainda não está disponível. A autenticação não autoriza uma
          organização, uma unidade nem os módulos de operação.
        </Text>
        <Link
          to="/app/account"
          className="brasea-halo-focus w-fit rounded-full text-sm font-medium text-primary"
        >
          Minha conta
        </Link>
      </div>
    </main>
  )
}
