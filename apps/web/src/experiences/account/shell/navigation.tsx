import { experienceIcon } from '../../workspace/navigation-icons.tsx'
import type { SidebarItem } from '../../workspace/components/Sidebar.tsx'

type Can = (permission: string) => boolean

/**
 * Destinos da sidebar autenticada. Cada item só aparece com a permissão efetiva do vínculo
 * atual; o servidor decide de novo em cada chamada. Os mesmos destinos do cabeçalho anterior
 * (Catálogo, Ingredientes, Empresa, Unidades, Equipe, Minha conta) continuam aqui.
 */
export function authenticatedNavigation(can: Can): {
  primary: SidebarItem[]
  footer: SidebarItem[]
} {
  const management = can('management.access')
  const primary: SidebarItem[] = [
    {
      id: 'overview',
      label: 'Visão geral',
      path: '/app/workspace',
      icon: experienceIcon('workspace'),
    },
  ]
  if (management && can('catalog.read')) {
    primary.push({
      id: 'catalog',
      label: 'Catálogo',
      path: '/app/management/products',
      icon: experienceIcon('products'),
      activePrefixes: ['/app/management/products', '/app/management/categories'],
    })
  }
  if (management && can('ingredients.read')) {
    primary.push({
      id: 'ingredients',
      label: 'Ingredientes',
      path: '/app/management/ingredients',
      icon: experienceIcon('ingredients'),
      activePrefixes: ['/app/management/ingredients', '/app/management/ingredient-categories'],
    })
  }
  if (management && can('inventory.read')) {
    primary.push({
      id: 'inventory',
      label: 'Estoque',
      path: '/app/management/inventory',
      icon: experienceIcon('inventory'),
      activePrefixes: ['/app/management/inventory'],
    })
  }

  if (can('recipes.read')) {
    primary.push({
      id: 'recipes',
      label: 'Fichas técnicas',
      path: '/app/management/recipes',
      icon: experienceIcon('recipes'),
      activePrefixes: ['/app/management/recipes'],
    })
  }
  if (management && can('costs.read')) {
    primary.push({
      id: 'costs',
      label: 'Custos',
      path: '/app/management/costs',
      icon: experienceIcon('ingredient-costs'),
      activePrefixes: ['/app/management/costs'],
    })
  }
  if (management && can('menu.read')) {
    primary.push({
      id: 'menu',
      label: 'Cardápio',
      path: '/app/management/menu',
      icon: experienceIcon('menu'),
      activePrefixes: ['/app/management/menu'],
    })
  }

  const footer: SidebarItem[] = []
  if (can('organization.update')) {
    footer.push({
      id: 'organization',
      label: 'Empresa',
      path: '/app/settings/organization',
      icon: experienceIcon('organization'),
    })
  }
  if (can('unit.create')) {
    footer.push({
      id: 'units',
      label: 'Unidades',
      path: '/app/settings/units',
      icon: experienceIcon('units'),
    })
  }
  if (can('membership.read')) {
    footer.push({
      id: 'team',
      label: 'Equipe',
      path: '/app/settings/team',
      icon: experienceIcon('team'),
    })
  }
  footer.push({
    id: 'account',
    label: 'Minha conta',
    path: '/app/account',
    icon: experienceIcon('account'),
  })
  return { primary, footer }
}

/** Destino de continuidade do workspace (`brasea.workspace.destination`) para cada rota. */
export function continuationFor(pathname: string) {
  if (pathname.startsWith('/app/management')) return 'management'
  if (pathname.startsWith('/app/settings/organization')) return 'organization'
  if (pathname.startsWith('/app/settings/units')) return 'units'
  if (pathname.startsWith('/app/settings/team')) return 'team'
  if (pathname.startsWith('/app/account')) return 'account'
  return null
}
