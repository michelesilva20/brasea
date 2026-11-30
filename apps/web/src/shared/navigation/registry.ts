/**
 * Destinos da pré-visualização. Metadado de interface: não autoriza acesso.
 * A busca e a trilha leem esta lista. Não há produtos, pedidos ou estoque aqui.
 */

export type NavPlacement = 'primary' | 'footer'

export interface NavCrumb {
  label: string
  to?: string
}

export interface NavDestination {
  id: string
  label: string
  description: string
  path: string
  group: 'navegacao' | 'sistema'
  order: number
  /** `available` só para a visão geral já desenhada. O restante abre um aviso. */
  availability: 'available' | 'unavailable'
  sidebar: false | NavPlacement
  /** Texto auxiliar já usado na navegação aprovada. */
  hint?: string
  /** Indicador numérico da pré-visualização aprovada. Não é contagem real. */
  badge?: string
  crumbs: NavCrumb[]
}

const preview = 'Pré-visualização'
const unavailable = 'Módulo ainda não disponível nesta pré-visualização.'

export const navigation: NavDestination[] = [
  {
    id: 'overview',
    label: 'Visão geral',
    description: 'Painel da operação nesta pré-visualização.',
    path: '/preview/workspace',
    group: 'navegacao',
    order: 10,
    availability: 'available',
    sidebar: 'primary',
    crumbs: [{ label: preview, to: '/preview/workspace' }, { label: 'Visão geral' }],
  },
  {
    id: 'management',
    label: 'Gestão',
    description: 'A área de gestão ainda não está implementada.',
    path: '/preview/management',
    group: 'navegacao',
    order: 15,
    availability: 'unavailable',
    sidebar: false,
    crumbs: [{ label: preview, to: '/preview/workspace' }, { label: 'Gestão' }],
  },
  {
    id: 'products',
    label: 'Produtos',
    description: unavailable,
    path: '/preview/management/products',
    group: 'navegacao',
    order: 20,
    availability: 'unavailable',
    sidebar: 'primary',
    crumbs: [
      { label: preview, to: '/preview/workspace' },
      { label: 'Gestão', to: '/preview/management' },
      { label: 'Produtos' },
    ],
  },
  {
    id: 'inventory',
    label: 'Estoque',
    description: unavailable,
    path: '/preview/management/inventory',
    group: 'navegacao',
    order: 30,
    availability: 'unavailable',
    sidebar: 'primary',
    crumbs: [
      { label: preview, to: '/preview/workspace' },
      { label: 'Gestão', to: '/preview/management' },
      { label: 'Estoque' },
    ],
  },
  {
    id: 'orders',
    label: 'Pedidos',
    description: unavailable,
    path: '/preview/management/orders',
    group: 'navegacao',
    order: 40,
    availability: 'unavailable',
    sidebar: 'primary',
    badge: '8',
    crumbs: [
      { label: preview, to: '/preview/workspace' },
      { label: 'Gestão', to: '/preview/management' },
      { label: 'Pedidos' },
    ],
  },
  {
    id: 'sales',
    label: 'Vendas',
    description: unavailable,
    path: '/preview/management/sales',
    group: 'navegacao',
    order: 50,
    availability: 'unavailable',
    sidebar: 'primary',
    crumbs: [
      { label: preview, to: '/preview/workspace' },
      { label: 'Gestão', to: '/preview/management' },
      { label: 'Vendas' },
    ],
  },
  {
    id: 'operations',
    label: 'Operação',
    description: unavailable,
    path: '/preview/management/operations',
    group: 'navegacao',
    order: 60,
    availability: 'unavailable',
    sidebar: 'primary',
    crumbs: [
      { label: preview, to: '/preview/workspace' },
      { label: 'Gestão', to: '/preview/management' },
      { label: 'Operação' },
    ],
  },
  {
    id: 'team',
    label: 'Equipe',
    description: unavailable,
    path: '/preview/management/team',
    group: 'navegacao',
    order: 70,
    availability: 'unavailable',
    sidebar: 'primary',
    crumbs: [
      { label: preview, to: '/preview/workspace' },
      { label: 'Gestão', to: '/preview/management' },
      { label: 'Equipe' },
    ],
  },
  {
    id: 'finance',
    label: 'Financeiro',
    description: unavailable,
    path: '/preview/management/finance',
    group: 'navegacao',
    order: 80,
    availability: 'unavailable',
    sidebar: 'primary',
    crumbs: [
      { label: preview, to: '/preview/workspace' },
      { label: 'Gestão', to: '/preview/management' },
      { label: 'Financeiro' },
    ],
  },
  {
    id: 'reports',
    label: 'Relatórios',
    description: unavailable,
    path: '/preview/management/reports',
    group: 'navegacao',
    order: 90,
    availability: 'unavailable',
    sidebar: 'primary',
    crumbs: [
      { label: preview, to: '/preview/workspace' },
      { label: 'Gestão', to: '/preview/management' },
      { label: 'Relatórios' },
    ],
  },
  {
    id: 'bloom',
    label: 'Bloom',
    description: 'A experiência Bloom ainda não está implementada.',
    path: '/preview/bloom',
    group: 'sistema',
    order: 190,
    availability: 'unavailable',
    sidebar: 'footer',
    hint: 'Inteligência operacional',
    crumbs: [{ label: preview, to: '/preview/workspace' }, { label: 'Bloom' }],
  },
  {
    id: 'settings',
    label: 'Configurações',
    description: unavailable,
    path: '/preview/management/settings',
    group: 'sistema',
    order: 200,
    availability: 'unavailable',
    sidebar: 'footer',
    crumbs: [{ label: preview, to: '/preview/workspace' }, { label: 'Configurações' }],
  },
]

export function sidebarItems(placement: NavPlacement) {
  return navigation.filter((item) => item.sidebar === placement).sort((a, b) => a.order - b.order)
}

export function findDestination(pathname: string) {
  return navigation.find((item) => item.path === pathname)
}

export function filterNavigation(query: string) {
  const term = query.trim().toLocaleLowerCase('pt-BR')
  const items = [...navigation].sort((a, b) => a.order - b.order)
  if (!term) return items
  return items.filter((item) => {
    const haystack = `${item.label} ${item.description} ${item.hint ?? ''}`.toLocaleLowerCase(
      'pt-BR',
    )
    return haystack.includes(term)
  })
}

export interface ExperienceDefinition {
  id: 'workspace' | 'management' | 'pos' | 'kitchen' | 'bloom'
  label: string
  description: string
  availability: 'available' | 'unavailable'
  /** Página real. Ausente quando não existe nem o aviso. */
  path?: string
  matches: (pathname: string) => boolean
}

export const experiences: ExperienceDefinition[] = [
  {
    id: 'workspace',
    label: 'Workspace',
    description: 'Visão geral da operação nesta pré-visualização.',
    availability: 'available',
    path: '/preview/workspace',
    matches: (pathname) => pathname === '/preview/workspace',
  },
  {
    id: 'management',
    label: 'Management',
    description: 'Módulos de gestão ainda não implementados.',
    availability: 'unavailable',
    path: '/preview/management',
    matches: (pathname) => pathname.startsWith('/preview/management'),
  },
  {
    id: 'pos',
    label: 'POS',
    description: 'Ponto de venda ainda não implementado.',
    availability: 'unavailable',
    matches: () => false,
  },
  {
    id: 'kitchen',
    label: 'Kitchen',
    description: 'Cozinha ainda não implementada.',
    availability: 'unavailable',
    matches: () => false,
  },
  {
    id: 'bloom',
    label: 'Bloom',
    description: 'Inteligência operacional ainda não implementada.',
    availability: 'unavailable',
    path: '/preview/bloom',
    matches: (pathname) => pathname === '/preview/bloom',
  },
]
