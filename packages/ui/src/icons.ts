/** Tamanhos de ícone da plataforma. Lucide para função; assets oficiais para marca e Bloom. */
export const iconSize = {
  sm: 16,
  md: 20,
  lg: 24,
  xl: 32,
} as const

export type IconSize = keyof typeof iconSize
