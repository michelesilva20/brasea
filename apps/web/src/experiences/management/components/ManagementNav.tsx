import { NavLink } from 'react-router'
import { cn } from '@brasea/ui'
import { useBusiness } from '../../organization/BusinessProvider.tsx'

/**
 * Seções funcionais de Management. Catálogo, ingredientes, estoque, fichas, cardápio e custos têm permissões distintas; a
 * navegação só mostra o que o vínculo atual pode consultar (o servidor decide de novo).
 */
export function ManagementNav({
  catalog = true,
  ingredients = true,
  inventory = true,
  recipes = true,
  menu = true,
  costs = true,
}: {
  catalog?: boolean
  ingredients?: boolean
  inventory?: boolean
  recipes?: boolean
  menu?: boolean
  costs?: boolean
}) {
  const item = ({ isActive }: { isActive: boolean }) =>
    cn(
      'brasea-halo-focus inline-flex min-h-10 items-center rounded-full px-4 text-sm font-medium transition-colors motion-reduce:transition-none',
      isActive ? 'bg-surface text-primary shadow-sm' : 'text-fg-muted hover:text-fg',
    )
  return (
    <nav
      aria-label="Management"
      className="flex w-fit max-w-full flex-wrap gap-1 rounded-[1.5rem] bg-elevated/70 p-1"
    >
      {catalog ? (
        <>
          <NavLink to="/app/management/products" className={item}>
            Produtos
          </NavLink>
          <NavLink to="/app/management/categories" className={item}>
            Categorias
          </NavLink>
        </>
      ) : null}
      {ingredients ? (
        <>
          <NavLink to="/app/management/ingredients" className={item}>
            Ingredientes
          </NavLink>
          <NavLink to="/app/management/ingredient-categories" className={item}>
            Categorias de ingrediente
          </NavLink>
        </>
      ) : null}
      {inventory ? (
        <>
          <NavLink to="/app/management/inventory" end className={item}>
            Estoque
          </NavLink>
          <NavLink to="/app/management/inventory/movements" className={item}>
            Movimentações
          </NavLink>
        </>
      ) : null}
      {recipes ? (
        <NavLink to="/app/management/recipes" className={item}>
          Fichas técnicas
        </NavLink>
      ) : null}
      {menu ? (
        <NavLink to="/app/management/menu" className={item}>
          Cardápio
        </NavLink>
      ) : null}
      {costs ? (
        <NavLink to="/app/management/costs" className={item}>
          Custos
        </NavLink>
      ) : null}
    </nav>
  )
}

/** Navegação de Management ligada ao contexto autorizado da sessão. */
export function ManagementSections() {
  const { can } = useBusiness()
  return (
    <ManagementNav
      catalog={can('catalog.read')}
      ingredients={can('ingredients.read')}
      inventory={can('inventory.read')}
      recipes={can('recipes.read')}
      menu={can('menu.read')}
      costs={can('costs.read')}
    />
  )
}
