import { Heading, Text } from '@brasea/ui'
import { useOutletContext } from 'react-router'
import { readCsrfToken } from '../session.ts'
import type { SessionSnapshot } from '../session.ts'

export function AuthenticatedHomePage() {
  const session = useOutletContext<Extract<SessionSnapshot, { status: 'authenticated' }>>()
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-3xl flex-col justify-center gap-8 px-6">
      <div className="flex flex-col gap-3">
        <Text variant="overline">BRASEA / Sessão</Text>
        <Heading as="h1" size="title">
          Sessão iniciada.
        </Heading>
        <Text variant="lead">{session.displayName}</Text>
        <Text>
          O contexto empresarial ainda não está disponível. A autenticação não autoriza uma
          organização, uma unidade nem os módulos de operação.
        </Text>
      </div>
      <form method="post" action="/api/v1/auth/logout" className="w-fit">
        <input type="hidden" name="_csrf" value={readCsrfToken()} />
        <button
          type="submit"
          className="brasea-halo-focus inline-flex min-h-11 items-center rounded-full px-4 text-sm font-medium text-primary"
        >
          Sair
        </button>
      </form>
    </main>
  )
}
