/**
 * Contexto demonstrativo de organização e unidade.
 * Fixture explícita. Não é autorização e não deve ser persistida como permissão.
 */

export type OrganizationStatus = 'ready' | 'loading' | 'empty' | 'unavailable'

export interface OrganizationContextValue {
  status: OrganizationStatus
  source: 'fixture' | 'none'
  organization: { id: string; name: string } | null
  unit: { id: string; name: string } | null
}

export const previewOrganization: OrganizationContextValue = {
  status: 'ready',
  source: 'fixture',
  organization: { id: 'fixture-forno-27', name: 'Forno 27' },
  unit: { id: 'fixture-centro', name: 'Unidade Centro' },
}
