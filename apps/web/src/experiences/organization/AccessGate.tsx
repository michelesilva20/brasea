import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { ErrorState, Heading, PageContainer, Text } from '@brasea/ui'
import { useProfile } from '../account/ProfileProvider.tsx'
import { useBusiness } from './BusinessProvider.tsx'
import { gateState } from './access-gate.ts'

export function AccessGate({ permission, children }: { permission: string; children: ReactNode }) {
  const business = useBusiness()
  const { snapshot, reload } = useProfile()
  const state = gateState(snapshot.status, business, permission)
  switch (state) {
    case 'allowed':
      return <>{children}</>
    case 'loading':
      return (
        <main className="px-6 py-10">
          <Text role="status" className="text-fg-muted">
            Carregando o contexto autorizado.
          </Text>
        </main>
      )
    case 'unavailable':
      return (
        <main className="px-4 py-10 sm:px-8">
          <PageContainer>
            <ErrorState
              title="Contexto indisponível"
              description="Não foi possível confirmar o vínculo com o serviço de identidade. Nada foi carregado nem alterado."
              onRetry={() => void (snapshot.status === 'ready' ? business.refresh() : reload())}
            />
          </PageContainer>
        </main>
      )
    case 'expired':
      return (
        <main className="px-4 py-10 sm:px-8">
          <PageContainer>
            <Heading as="h1" size="title">
              Sessão expirada
            </Heading>
            <Text className="text-fg-muted">Entre de novo para continuar.</Text>
            <Link className="brasea-halo-focus rounded-full font-medium text-primary" to="/login">
              Entrar de novo
            </Link>
          </PageContainer>
        </main>
      )
    case 'denied':
      return <Denied />
  }
}

function Denied() {
  return (
    <main>
      <PageContainer>
        <Heading as="h1" size="title">
          Acesso indisponível
        </Heading>
        <Text className="text-fg-muted">Esta área não faz parte do vínculo atual.</Text>
      </PageContainer>
    </main>
  )
}
