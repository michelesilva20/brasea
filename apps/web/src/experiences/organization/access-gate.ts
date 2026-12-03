import type { ProfileSnapshot } from '../account/profile.ts'
import type { useBusiness } from './BusinessProvider.tsx'

export type GateState = 'loading' | 'allowed' | 'denied' | 'unavailable' | 'expired'

type BusinessView = Pick<ReturnType<typeof useBusiness>, 'organizations' | 'access' | 'can'>

/**
 * Decide o que a área protegida mostra. Só "carregando" enquanto existe uma consulta em
 * andamento: falha do Identity (perfil, organizações ou contexto) vira estado de
 * indisponibilidade com nova tentativa, nunca um carregamento sem fim nem um falso "sem
 * acesso". A decisão efetiva continua no servidor em cada chamada.
 */
export function gateState(
  profile: ProfileSnapshot['status'],
  business: BusinessView,
  permission: string,
): GateState {
  const { organizations, access } = business
  if (profile === 'expired' || organizations.status === 'expired' || access.status === 'expired') {
    return 'expired'
  }
  if (profile === 'unavailable' || profile === 'error') return 'unavailable'
  if (profile === 'loading') return 'loading'
  if (profile !== 'ready') return 'denied'
  if (organizations.status === 'error' || access.status === 'error') return 'unavailable'
  if (organizations.status === 'ready' && organizations.items.length === 0) return 'denied'
  if (organizations.status !== 'ready') return 'loading'
  if (access.status === 'idle' || access.status === 'loading') return 'loading'
  return access.status === 'ready' && business.can(permission) ? 'allowed' : 'denied'
}
