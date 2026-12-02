import { createContext, useContext, type ReactNode } from 'react'
import { previewOrganization, type OrganizationContextValue } from './organization.ts'

const OrganizationContext = createContext<OrganizationContextValue>(previewOrganization)

export function OrganizationProvider({
  value = previewOrganization,
  children,
}: {
  value?: OrganizationContextValue
  children: ReactNode
}) {
  return <OrganizationContext.Provider value={value}>{children}</OrganizationContext.Provider>
}

export function useOrganization() {
  return useContext(OrganizationContext)
}
