import type { ReactNode } from 'react'
import { ThemeProvider } from '@brasea/ui'

/** Provedores globais. Hoje: tema (preferência visual persistida). */
export function AppProviders({ children }: { children: ReactNode }) {
  return <ThemeProvider>{children}</ThemeProvider>
}
