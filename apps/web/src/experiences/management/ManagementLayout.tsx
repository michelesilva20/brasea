import { Navigate, Outlet } from 'react-router'
import { ToastProvider } from '@brasea/ui'
import { AccessGate } from '../organization/AccessGate.tsx'
import { useBusiness } from '../organization/BusinessProvider.tsx'

/**
 * Management autenticado. Destinos funcionais: catálogo (ENG-014), ingredientes (ENG-015),
 * estoque (ENG-016), fichas técnicas (ENG-017) e custos (ENG-018); pedidos, financeiro e analytics
 * continuam fora. A permissão efetiva vem do Identity e o operations-service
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
  if (can('recipes.read')) return <Navigate to="/app/management/recipes" replace />
  if (can('menu.read')) return <Navigate to="/app/management/menu" replace />
  if (can('costs.read')) return <Navigate to="/app/management/costs" replace />
  return <AccessGate permission="catalog.read">{null}</AccessGate>
}

/**
 * Fichas técnicas (ENG-017). Ficam sob /app/management, mas a cozinha tem recipes.read sem
 * management.access (matriz 2026.12.09): por isso o portão aqui é só recipes.read. O
 * operations-service decide de novo em cada chamada.
 */
export function RecipesLayout() {
  const { organizationId, unitId } = useBusiness()
  return (
    <AccessGate permission="recipes.read">
      <ToastProvider>
        <Outlet key={`${organizationId ?? '-'}:${unitId ?? '-'}`} />
      </ToastProvider>
    </AccessGate>
  )
}
