import type { ReactNode } from 'react'
import { Heading, PageContainer, Text } from '@brasea/ui'
import { useBusiness } from './BusinessProvider.tsx'

export function AccessGate({ permission, children }: { permission: string; children: ReactNode }) {
  const business = useBusiness()
  if (business.organizations.status === 'ready' && business.organizations.items.length === 0) {
    return <Denied />
  }
  if (business.access.status === 'idle' || business.access.status === 'loading') {
    return (
      <main className="px-6 py-10">
        <Text className="text-fg-muted">Carregando o contexto autorizado.</Text>
      </main>
    )
  }
  if (business.access.status !== 'ready' || !business.can(permission)) return <Denied />
  return <>{children}</>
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
