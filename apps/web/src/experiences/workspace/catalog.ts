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
  /** Permissões do destino funcional. Sem elas, a experiência não tem destino disponível. */
  destinationPermissions?: string[]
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
    description: 'Catálogo de produtos e categorias. Estoque, pedidos e financeiro ainda não.',
    destination: '/app/management/products',
    requiredPermissions: ['management.access'],
    destinationPermissions: ['catalog.read'],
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
  const functional = (definition.destinationPermissions ?? []).every((permission) =>
    allows(context.permissions, permission),
  )
  if (!functional) {
    return { ...definition, availability: 'NOT_IMPLEMENTED' }
  }
  if (definition.requiresOrganization && !context.hasOrganization) {
    return { ...definition, availability: 'MISSING_CONTEXT' }
  }
  if (definition.requiresUnit && !context.hasUnit) {
    return { ...definition, availability: 'MISSING_CONTEXT' }
  }
  return { ...definition, availability: 'AVAILABLE' }
}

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

/** Destinos da busca autenticada. Experiências sem autorização ficam de fora. */
export function commandEntries(resolved: ResolvedExperience[]): CommandEntry[] {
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
  return [workspace, ...rest]
}
