import { allows } from '../organization/business.ts'

/**
 * Catálogo da área autenticada. A permissão efetiva vem do backend.
 * Disponibilidade funcional não se confunde com autorização.
 */
export type ExperienceAvailability =
  'AVAILABLE' | 'NOT_IMPLEMENTED' | 'TEMPORARILY_UNAVAILABLE' | 'UNAUTHORIZED' | 'MISSING_CONTEXT'

export type ExperienceGroup = 'launcher' | 'space'

export interface ExperienceDefinition {
  id: string
  displayName: string
  description: string
  destination: string | null
  requiredPermissions: string[]
  /**
   * Destinos funcionais em ordem de preferência, cada um com a sua permissão. O primeiro
   * autorizado vira o destino; sem nenhum, a experiência não tem destino disponível.
   */
  destinations?: Array<{ path: string; permission: string }>
  requiresOrganization: boolean
  requiresUnit: boolean
  implemented: boolean
  group: ExperienceGroup
  order: number
}

export interface ExperienceContext {
  permissions: string[]
  hasOrganization: boolean
  hasUnit: boolean
}

export interface ResolvedExperience extends ExperienceDefinition {
  availability: ExperienceAvailability
}

export const LAST_DESTINATION_KEY = 'brasea.workspace.destination'

export const experienceCatalog: ExperienceDefinition[] = [
  {
    id: 'management',
    displayName: 'Management',
    description:
      'Catálogo de produtos, ingredientes, estoque por unidade, fichas técnicas, cardápio por unidade e custos. Pedidos e financeiro ainda não.',
    destination: '/app/management/products',
    requiredPermissions: ['management.access'],
    destinations: [
      { path: '/app/management/products', permission: 'catalog.read' },
      { path: '/app/management/ingredients', permission: 'ingredients.read' },
      { path: '/app/management/inventory', permission: 'inventory.read' },
      { path: '/app/management/recipes', permission: 'recipes.read' },
      { path: '/app/management/menu', permission: 'menu.read' },
      { path: '/app/management/costs', permission: 'costs.read' },
    ],
    requiresOrganization: true,
    requiresUnit: false,
    implemented: true,
    group: 'launcher',
    order: 10,
  },
  {
    id: 'pos',
    displayName: 'POS',
    description: 'Atendimento no salão. O módulo ainda não está implementado.',
    destination: null,
    requiredPermissions: ['pos.access'],
    requiresOrganization: true,
    requiresUnit: true,
    implemented: false,
    group: 'launcher',
    order: 20,
  },
  {
    id: 'kitchen',
    displayName: 'Kitchen',
    description: 'Produção da cozinha. O módulo ainda não está implementado.',
    destination: null,
    requiredPermissions: ['kitchen.access'],
    requiresOrganization: true,
    requiresUnit: true,
    implemented: false,
    group: 'launcher',
    order: 30,
  },
  {
    id: 'bloom',
    displayName: 'Bloom',
    description: 'Inteligência operacional. O módulo ainda não está implementado.',
    destination: null,
    requiredPermissions: ['bloom.access'],
    requiresOrganization: true,
    requiresUnit: false,
    implemented: false,
    group: 'launcher',
    order: 40,
  },
  {
    id: 'account',
    displayName: 'Minha conta',
    description: 'Nome e dados do perfil persistido.',
    destination: '/app/account',
    requiredPermissions: [],
    requiresOrganization: false,
    requiresUnit: false,
    implemented: true,
    group: 'space',
    order: 50,
  },
  {
    id: 'organization',
    displayName: 'Organização',
    description: 'Dados da empresa do vínculo atual.',
    destination: '/app/settings/organization',
    requiredPermissions: ['organization.update'],
    requiresOrganization: true,
    requiresUnit: false,
    implemented: true,
    group: 'space',
    order: 60,
  },
  {
    id: 'units',
    displayName: 'Unidades',
    description: 'Unidades operacionais da organização.',
    destination: '/app/settings/units',
    requiredPermissions: ['unit.create'],
    requiresOrganization: true,
    requiresUnit: false,
    implemented: true,
    group: 'space',
    order: 70,
  },
  {
    id: 'team',
    displayName: 'Equipe e acessos',
    description: 'Papéis e unidades dos vínculos autorizados.',
    destination: '/app/settings/team',
    requiredPermissions: ['membership.read'],
    requiresOrganization: true,
    requiresUnit: false,
    implemented: true,
    group: 'space',
    order: 80,
  },
]

export function resolveExperience(
  definition: ExperienceDefinition,
  context: ExperienceContext,
): ResolvedExperience {
  const permitted = definition.requiredPermissions.every((permission) =>
    allows(context.permissions, permission),
  )
  if (!permitted) {
    return { ...definition, availability: 'UNAUTHORIZED' }
  }
  if (!definition.implemented || !definition.destination) {
    return { ...definition, availability: 'NOT_IMPLEMENTED' }
  }
  let destination = definition.destination
  if (definition.destinations) {
    const first = definition.destinations.find((item) =>
      allows(context.permissions, item.permission),
    )
    if (!first) {
      return { ...definition, availability: 'NOT_IMPLEMENTED' }
    }
    destination = first.path
  }
  if (definition.requiresOrganization && !context.hasOrganization) {
    return { ...definition, destination, availability: 'MISSING_CONTEXT' }
  }
  if (definition.requiresUnit && !context.hasUnit) {
    return { ...definition, destination, availability: 'MISSING_CONTEXT' }
  }
  return { ...definition, destination, availability: 'AVAILABLE' }
}

/**
 * Seções funcionais de Management para a busca autenticada. Cada uma exige a sua
 * permissão; o operations-service decide de novo em cada chamada.
 */
export const managementSections: Array<{
  id: string
  label: string
  description: string
  path: string
  permission: string
  /** Fichas técnicas também valem para quem só tem recipes.read (cozinha), sem Management. */
  standalone?: boolean
}> = [
  {
    id: 'products',
    label: 'Produtos',
    description: 'Produtos comercializáveis do catálogo.',
    path: '/app/management/products',
    permission: 'catalog.read',
  },
  {
    id: 'categories',
    label: 'Categorias de produto',
    description: 'Organização do catálogo de produtos.',
    path: '/app/management/categories',
    permission: 'catalog.read',
  },
  {
    id: 'ingredients',
    label: 'Ingredientes',
    description: 'Insumos com dimensão e unidade base.',
    path: '/app/management/ingredients',
    permission: 'ingredients.read',
  },
  {
    id: 'ingredient-categories',
    label: 'Categorias de ingrediente',
    description: 'Organização dos insumos.',
    path: '/app/management/ingredient-categories',
    permission: 'ingredients.read',
  },
  {
    id: 'inventory',
    label: 'Estoque',
    description: 'Saldo real por ingrediente na unidade.',
    path: '/app/management/inventory',
    permission: 'inventory.read',
  },
  {
    id: 'inventory-movements',
    label: 'Movimentações de estoque',
    description: 'Histórico imutável de entradas, ajustes, perdas e contagens.',
    path: '/app/management/inventory/movements',
    permission: 'inventory.read',
  },
  {
    id: 'recipes',
    label: 'Fichas técnicas',
    description: 'Receitas com rendimento, ingredientes, preparo e versões publicadas.',
    path: '/app/management/recipes',
    permission: 'recipes.read',
    standalone: true,
  },
  {
    id: 'menu',
    label: 'Cardápio',
    description: 'O que a unidade oferece, com preço local, pausas e ordem das seções.',
    path: '/app/management/menu',
    permission: 'menu.read',
  },
  {
    id: 'ingredient-costs',
    label: 'Custo dos ingredientes',
    description: 'Valor pago por ingrediente, com histórico.',
    path: '/app/management/costs',
    permission: 'costs.read',
  },
  {
    id: 'recipe-costs',
    label: 'Custo das receitas',
    description: 'Custo por porção, custo sobre o preço e margem.',
    path: '/app/management/costs/recipes',
    permission: 'costs.read',
  },
]

export function resolveCatalog(context: ExperienceContext) {
  return experienceCatalog
    .map((definition) => resolveExperience(definition, context))
    .sort((left, right) => left.order - right.order)
}

export function visibleExperiences(resolved: ResolvedExperience[]) {
  return resolved.filter((item) => item.availability !== 'UNAUTHORIZED')
}

export function availabilityLabel(availability: ExperienceAvailability) {
  switch (availability) {
    case 'AVAILABLE':
      return 'Disponível'
    case 'NOT_IMPLEMENTED':
      return 'Ainda não disponível'
    case 'TEMPORARILY_UNAVAILABLE':
      return 'Indisponível no momento'
    case 'MISSING_CONTEXT':
      return 'Aguardando contexto'
    case 'UNAUTHORIZED':
      return 'Sem autorização'
  }
}

export function rememberDestination(id: string) {
  const definition = experienceCatalog.find((item) => item.id === id)
  if (!definition?.implemented || !definition.destination) return
  window.localStorage.setItem(LAST_DESTINATION_KEY, id)
}

export function peekContinuation(resolved: ResolvedExperience[]) {
  const id = window.localStorage.getItem(LAST_DESTINATION_KEY)
  if (!id) return null
  return resolved.find((item) => item.id === id && item.availability === 'AVAILABLE') ?? null
}

export function readContinuation(resolved: ResolvedExperience[]) {
  const match = peekContinuation(resolved)
  if (!match && window.localStorage.getItem(LAST_DESTINATION_KEY)) {
    window.localStorage.removeItem(LAST_DESTINATION_KEY)
  }
  return match
}

export interface CommandEntry {
  id: string
  label: string
  description: string
  path: string | null
  group: 'navegacao' | 'sistema'
  status: string
  executable: boolean
}

/**
 * Destinos da busca autenticada. Experiências sem autorização ficam de fora; as seções de
 * Management só aparecem com Management disponível e a permissão de cada seção.
 */
export function commandEntries(
  resolved: ResolvedExperience[],
  permissions: string[] = [],
): CommandEntry[] {
  const workspace: CommandEntry = {
    id: 'workspace',
    label: 'Workspace',
    description: 'Central autenticada.',
    path: '/app/workspace',
    group: 'navegacao',
    status: availabilityLabel('AVAILABLE'),
    executable: true,
  }
  const rest = visibleExperiences(resolved).map((item) => ({
    id: item.id,
    label: item.displayName,
    description: item.description,
    path: item.availability === 'AVAILABLE' ? item.destination : null,
    group: item.group === 'launcher' ? ('navegacao' as const) : ('sistema' as const),
    status: availabilityLabel(item.availability),
    executable: item.availability === 'AVAILABLE' && Boolean(item.destination),
  }))
  const management = resolved.find((item) => item.id === 'management')
  const managementAvailable = management?.availability === 'AVAILABLE'
  const sections: CommandEntry[] = managementSections
    .filter(
      (section) =>
        (managementAvailable || section.standalone) && allows(permissions, section.permission),
    )
    .map((section) => ({
      id: section.id,
      label: section.label,
      description: section.description,
      path: section.path,
      group: 'navegacao' as const,
      status: availabilityLabel('AVAILABLE'),
      executable: true,
    }))
  const index = rest.findIndex((item) => item.id === 'management')
  return index < 0
    ? [workspace, ...rest]
    : [workspace, ...rest.slice(0, index + 1), ...sections, ...rest.slice(index + 1)]
}
