import { describe, expect, it } from 'vitest'
import { gateState } from './access-gate.ts'
import { allows } from './business.ts'

type View = Parameters<typeof gateState>[1]

const organization = {
  id: 'org-1',
  name: 'Casa',
} as unknown as Extract<View['organizations'], { status: 'ready' }>['items'][number]

function view(
  organizations: View['organizations'],
  access: View['access'] = { status: 'idle', permissions: [] },
): View {
  return { organizations, access, can: (permission) => allows(access.permissions, permission) }
}

const ready: View['organizations'] = { status: 'ready', items: [organization] }

describe('portão de acesso', () => {
  it('não fica carregando para sempre quando o Identity derruba o perfil', () => {
    expect(gateState('unavailable', view({ status: 'idle' }), 'ingredients.read')).toBe(
      'unavailable',
    )
    expect(gateState('error', view({ status: 'idle' }), 'ingredients.read')).toBe('unavailable')
  })

  it('mostra indisponibilidade quando organizações ou contexto falham', () => {
    expect(gateState('ready', view({ status: 'error' }), 'catalog.read')).toBe('unavailable')
    expect(
      gateState('ready', view(ready, { status: 'error', permissions: [] }), 'catalog.read'),
    ).toBe('unavailable')
  })

  it('carrega só enquanto há consulta em andamento', () => {
    expect(gateState('loading', view({ status: 'idle' }), 'catalog.read')).toBe('loading')
    expect(gateState('ready', view({ status: 'loading' }), 'catalog.read')).toBe('loading')
    expect(
      gateState('ready', view(ready, { status: 'loading', permissions: [] }), 'catalog.read'),
    ).toBe('loading')
  })

  it('separa sessão expirada, vínculo ausente e permissão', () => {
    expect(gateState('expired', view({ status: 'idle' }), 'catalog.read')).toBe('expired')
    expect(gateState('ready', view({ status: 'expired' }), 'catalog.read')).toBe('expired')
    expect(gateState('suspended', view({ status: 'idle' }), 'catalog.read')).toBe('denied')
    expect(gateState('ready', view({ status: 'ready', items: [] }), 'catalog.read')).toBe('denied')
    expect(
      gateState('ready', view(ready, { status: 'denied', permissions: [] }), 'catalog.read'),
    ).toBe('denied')
    const access = {
      status: 'ready',
      permissions: ['ingredients.read'],
    } as unknown as View['access']
    expect(gateState('ready', view(ready, access), 'ingredients.read')).toBe('allowed')
    expect(gateState('ready', view(ready, access), 'ingredients.manage')).toBe('denied')
  })
})
