import { Outlet } from 'react-router'
import { ToastProvider } from '@brasea/ui'
import { AccessGate } from '../organization/AccessGate.tsx'
import { useBusiness } from '../organization/BusinessProvider.tsx'

/**
 * Management autenticado (ENG-014). O único destino funcional é o catálogo; estoque,
 * pedidos, financeiro e analytics continuam fora. A permissão efetiva vem do Identity e o
 * operations-service decide de novo em cada chamada. A troca de organização ou unidade
 * remonta as páginas: filtros, seleção e dados do contexto anterior são descartados.
 */
export function ManagementLayout() {
  const { organizationId, unitId } = useBusiness()
  return (
    <AccessGate permission="catalog.read">
      <ToastProvider>
        <Outlet key={`${organizationId ?? '-'}:${unitId ?? '-'}`} />
      </ToastProvider>
    </AccessGate>
  )
}
