import {
  commandEntries,
  readContinuation,
  rememberDestination,
  resolveCatalog,
  visibleExperiences,
  type ExperienceContext,
} from './catalog.ts'

const owner: ExperienceContext = {
  permissions: [
    'organization.read',
    'organization.update',
    'unit.read',
    'unit.create',
    'unit.update',
    'membership.read',
    'membership.assign',
    'membership.update',
    'membership.suspend',
    'context.read',
    'management.access',
    'catalog.read',
    'catalog.manage',
    'inventory.read',
    'inventory.manage',
    'pos.access',
    'kitchen.access',
    'analytics.read',
    'bloom.access',
  ],
  hasOrganization: true,
  hasUnit: true,
}

const manager: ExperienceContext = {
  permissions: [
    'organization.read',
    'unit.read',
    'membership.read',
    'context.read',
    'management.access',
    'catalog.read',
    'inventory.read',
    'analytics.read',
  ],
  hasOrganization: true,
  hasUnit: true,
}

const cashier: ExperienceContext = {
  permissions: ['unit.read', 'context.read', 'pos.access'],
  hasOrganization: true,
  hasUnit: true,
}

const kitchen: ExperienceContext = {
  permissions: ['unit.read', 'context.read', 'kitchen.access'],
  hasOrganization: true,
  hasUnit: true,
}

function ids(context: ExperienceContext) {
  return visibleExperiences(resolveCatalog(context)).map((item) => item.id)
}

describe('catálogo do workspace', () => {
  afterEach(() => window.localStorage.clear())

  it('separa autorização de disponibilidade para o proprietário', () => {
    const visible = visibleExperiences(resolveCatalog(owner))
    expect(visible.map((item) => item.id)).toEqual([
      'management',
      'pos',
      'kitchen',
      'bloom',
      'account',
      'organization',
      'units',
      'team',
    ])
    // ENG-014: o catálogo é o primeiro destino funcional de Management.
    expect(visible.find((item) => item.id === 'management')?.availability).toBe('AVAILABLE')
    expect(visible.find((item) => item.id === 'management')?.destination).toBe(
      '/app/management/products',
    )
    expect(visible.find((item) => item.id === 'team')?.availability).toBe('AVAILABLE')
    expect(visible.find((item) => item.id === 'pos')?.destination).toBeNull()
  })

  it('mostra ao gestor o catálogo em leitura e a equipe, sem ações do proprietário', () => {
    expect(ids(manager)).toEqual(['management', 'account', 'team'])
    const management = resolveCatalog(manager).find((item) => item.id === 'management')
    expect(management?.availability).toBe('AVAILABLE')
    expect(resolveCatalog(manager).find((item) => item.id === 'organization')?.availability).toBe(
      'UNAUTHORIZED',
    )
    expect(resolveCatalog(manager).find((item) => item.id === 'pos')?.availability).toBe(
      'UNAUTHORIZED',
    )
  })

  it('não oferece Management sem destino funcional autorizado', () => {
    const withoutCatalog: ExperienceContext = {
      permissions: ['management.access', 'context.read'],
      hasOrganization: true,
      hasUnit: true,
    }
    const management = resolveCatalog(withoutCatalog).find((item) => item.id === 'management')
    expect(management?.availability).toBe('NOT_IMPLEMENTED')
    expect(resolveCatalog(cashier).find((item) => item.id === 'management')?.availability).toBe(
      'UNAUTHORIZED',
    )
  })

  it('direciona o caixa ao ponto de venda ainda não implementado', () => {
    expect(ids(cashier)).toEqual(['pos', 'account'])
    expect(resolveCatalog(cashier).find((item) => item.id === 'pos')?.availability).toBe(
      'NOT_IMPLEMENTED',
    )
    expect(resolveCatalog(cashier).find((item) => item.id === 'team')?.availability).toBe(
      'UNAUTHORIZED',
    )
  })

  it('direciona a cozinha à produção ainda não implementada', () => {
    expect(ids(kitchen)).toEqual(['kitchen', 'account'])
    expect(resolveCatalog(kitchen).find((item) => item.id === 'kitchen')?.availability).toBe(
      'NOT_IMPLEMENTED',
    )
    expect(resolveCatalog(kitchen).find((item) => item.id === 'pos')?.availability).toBe(
      'UNAUTHORIZED',
    )
  })

  it('não restaura um destino que deixou de ser autorizado', () => {
    rememberDestination('team')
    expect(readContinuation(resolveCatalog(owner))?.id).toBe('team')
    expect(readContinuation(resolveCatalog(cashier))).toBeNull()
    expect(window.localStorage.getItem('brasea.workspace.destination')).toBeNull()
  })

  it('não grava continuidade de um módulo inexistente', () => {
    rememberDestination('pos')
    expect(window.localStorage.getItem('brasea.workspace.destination')).toBeNull()
  })

  it('pede contexto quando a organização ainda não existe', () => {
    const resolved = resolveCatalog({ ...owner, hasOrganization: false, hasUnit: false })
    expect(resolved.find((item) => item.id === 'team')?.availability).toBe('MISSING_CONTEXT')
    expect(resolved.find((item) => item.id === 'account')?.availability).toBe('AVAILABLE')
  })

  it('não oferece o ponto de venda como destino executável', () => {
    const pos = commandEntries(resolveCatalog(owner)).find((item) => item.id === 'pos')
    expect(pos?.executable).toBe(false)
    expect(pos?.path).toBeNull()
    expect(pos?.status).toBe('Ainda não disponível')
    expect(commandEntries(resolveCatalog(cashier)).some((item) => item.id === 'team')).toBe(false)
  })
})
