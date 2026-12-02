export { brand, radiusPx, semanticDark, semanticLight, spacingPx } from './tokens.generated.ts'

/** Chave de persistência exclusiva da preferência visual de tema. */
export const THEME_STORAGE_KEY = 'brasea.theme'

export type ThemeMode = 'light' | 'dark' | 'system'
export type ResolvedTheme = 'light' | 'dark'
