import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react'
import { THEME_STORAGE_KEY, type ResolvedTheme, type ThemeMode } from '@brasea/design-tokens'

interface ThemeContextValue {
  /** Preferência escolhida (inclui `system`). */
  mode: ThemeMode
  /** Tema efetivamente aplicado. */
  resolvedTheme: ResolvedTheme
  setMode: (mode: ThemeMode) => void
  /** Alterna entre claro e escuro a partir do tema efetivo. */
  toggle: () => void
}

const ThemeContext = createContext<ThemeContextValue | null>(null)

const isMode = (value: unknown): value is ThemeMode =>
  value === 'light' || value === 'dark' || value === 'system'

function readStoredMode(storageKey: string): ThemeMode | null {
  try {
    const stored = window.localStorage.getItem(storageKey)
    return isMode(stored) ? stored : null
  } catch {
    return null
  }
}

function systemTheme(): ResolvedTheme {
  if (typeof window.matchMedia !== 'function') return 'light'
  return window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'
}

function prefersReducedMotion(): boolean {
  if (typeof window.matchMedia !== 'function') return false
  return window.matchMedia('(prefers-reduced-motion: reduce)').matches
}

export interface ThemeProviderProps {
  children: ReactNode
  /** Modo inicial quando não há preferência persistida. */
  defaultMode?: ThemeMode
  storageKey?: string
}

/**
 * Provedor de tema. Persiste exclusivamente a preferência visual (`light`, `dark` ou `system`).
 * O script inline de `index.html` aplica `data-theme` antes da hidratação para evitar flash.
 */
export function ThemeProvider({
  children,
  defaultMode = 'system',
  storageKey = THEME_STORAGE_KEY,
}: ThemeProviderProps) {
  const [mode, setModeState] = useState<ThemeMode>(() => readStoredMode(storageKey) ?? defaultMode)
  const [system, setSystem] = useState<ResolvedTheme>(() => systemTheme())

  useEffect(() => {
    if (typeof window.matchMedia !== 'function') return
    const query = window.matchMedia('(prefers-color-scheme: dark)')
    const onChange = () => setSystem(query.matches ? 'dark' : 'light')
    query.addEventListener('change', onChange)
    return () => query.removeEventListener('change', onChange)
  }, [])

  const resolvedTheme: ResolvedTheme = mode === 'system' ? system : mode

  useEffect(() => {
    const root = document.documentElement
    if (root.dataset['theme'] === resolvedTheme) return
    if (!prefersReducedMotion()) {
      root.classList.add('brasea-theme-transition')
      window.setTimeout(() => root.classList.remove('brasea-theme-transition'), 300)
    }
    root.dataset['theme'] = resolvedTheme
    root.style.colorScheme = resolvedTheme
  }, [resolvedTheme])

  const setMode = useCallback(
    (next: ThemeMode) => {
      setModeState(next)
      try {
        window.localStorage.setItem(storageKey, next)
      } catch {
        /* armazenamento indisponível: a preferência vale apenas nesta sessão */
      }
    },
    [storageKey],
  )

  const toggle = useCallback(() => {
    setMode(resolvedTheme === 'dark' ? 'light' : 'dark')
  }, [resolvedTheme, setMode])

  const value = useMemo(
    () => ({ mode, resolvedTheme, setMode, toggle }),
    [mode, resolvedTheme, setMode, toggle],
  )

  return <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>
}

export function useTheme(): ThemeContextValue {
  const context = useContext(ThemeContext)
  if (!context) throw new Error('useTheme deve ser usado dentro de <ThemeProvider>.')
  return context
}
