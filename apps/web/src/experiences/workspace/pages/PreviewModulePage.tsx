import { useLocation, useNavigate } from 'react-router'
import { Button, EmptyPageState, PageContainer, PageErrorState, PageHeader } from '@brasea/ui'
import { findDestination } from '../../../shared/navigation/registry.ts'
import { RouteBreadcrumb } from '../components/RouteBreadcrumb.tsx'

/** Página de um módulo que ainda não existe. Não simula cadastro, lista ou operação. */
export function PreviewModulePage() {
  const { pathname } = useLocation()
  const navigate = useNavigate()
  const destination = findDestination(pathname)

  if (!destination) {
    return (
      <PageContainer>
        <PageErrorState title="Esta pré-visualização não inclui essa página." />
      </PageContainer>
    )
  }

  return (
    <PageContainer>
      <RouteBreadcrumb items={destination.crumbs} />
      <PageHeader
        eyebrow="Pré-visualização"
        title={destination.label}
        description={destination.description}
        actions={
          <Button variant="outline" onClick={() => navigate('/preview/workspace')}>
            Voltar à visão geral
          </Button>
        }
      />
      <EmptyPageState
        title="Módulo indisponível"
        description="Nenhuma função de negócio foi implementada. Esta página só reserva o destino da navegação."
      />
    </PageContainer>
  )
}
