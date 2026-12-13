import { authenticatedNavigation } from './navigation.tsx'

describe('navegação autenticada dos módulos operacionais', () => {
  it('expõe fichas, custos e cardápio para quem tem as permissões de leitura', () => {
    const permissions = new Set(['management.access', 'recipes.read', 'costs.read', 'menu.read'])
    const { primary } = authenticatedNavigation((permission) => permissions.has(permission))
    expect(primary.map(({ id, path }) => [id, path])).toEqual([
      ['overview', '/app/workspace'],
      ['recipes', '/app/management/recipes'],
      ['costs', '/app/management/costs'],
      ['menu', '/app/management/menu'],
    ])
  })

  it('exibe fichas para o contexto de cozinha sem liberar os demais módulos', () => {
    const { primary } = authenticatedNavigation((permission) => permission === 'recipes.read')
    expect(primary.map(({ id }) => id)).toEqual(['overview', 'recipes'])
  })
})
