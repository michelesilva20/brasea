import { Navigate, Outlet } from 'react-router'
import { ToastProvider } from '@brasea/ui'
import { AccessGate } from '../organization/AccessGate.tsx'
import { useBusiness } from '../organization/BusinessProvider.tsx'

/**
 * Management autenticado. Destinos funcionais: catálogo (ENG-014, catalog.read) e
 * ingredientes (ENG-015, ingredients.read); estoque, receitas, pedidos, financeiro e
 * analytics continuam fora. A permissão efetiva vem do Identity e o operations-service
 * decide de novo em cada chamada. A troca de organização ou unidade remonta as páginas:
 * filtros, seleção e dados do contexto anterior são descartados.
 */
export function ManagementLayout() {
  const { organizationId, unitId } = useBusiness()
  return (
    <AccessGate permission="management.access">
      <ToastProvider>
        <Outlet key={`${organizationId ?? '-'}:${unitId ?? '-'}`} />
      </ToastProvider>
    </AccessGate>
  )
}

/** Primeiro destino autorizado de Management: catálogo, senão ingredientes. */
export function ManagementIndex() {
  const { can } = useBusiness()
  if (can('catalog.read')) return <Navigate to="/app/management/products" replace />
  if (can('ingredients.read')) return <Navigate to="/app/management/ingredients" replace />
  if (can('inventory.read')) return <Navigate to="/app/management/inventory" replace />
  return <AccessGate permission="catalog.read">{null}</AccessGate>
}
