import { useCallback, useState } from 'react'

/** Preferência visual. Não guarda dados de pessoa, sessão ou permissão. */
export const SIDEBAR_STORAGE_KEY = 'brasea.sidebar'

export type SidebarMode = 'expanded' | 'collapsed'

function readMode(): SidebarMode {
  try {
    return window.localStorage.getItem(SIDEBAR_STORAGE_KEY) === 'collapsed'
      ? 'collapsed'
      : 'expanded'
  } catch {
    return 'expanded'
  }
}

export function useSidebarPreference() {
  const [mode, setMode] = useState<SidebarMode>(readMode)

  const set = useCallback((next: SidebarMode) => {
    setMode(next)
    try {
      window.localStorage.setItem(SIDEBAR_STORAGE_KEY, next)
    } catch {
      /* a preferência vale só nesta montagem */
    }
  }, [])

  const toggle = useCallback(() => {
    set(mode === 'collapsed' ? 'expanded' : 'collapsed')
  }, [mode, set])

  return { mode, collapsed: mode === 'collapsed', set, toggle }
}
