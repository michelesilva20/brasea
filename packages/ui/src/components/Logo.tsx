import type { ImgHTMLAttributes } from 'react'
import { LOGO_VIEWBOX, logos, type LogoVariant } from '@brasea/brand-assets'
import { useTheme } from '../theme/ThemeProvider.tsx'

export type LogoContext = 'canvas' | 'editorial'

export interface LogoProps extends Omit<
  ImgHTMLAttributes<HTMLImageElement>,
  'src' | 'width' | 'height'
> {
  /** Variante oficial explícita. Quando omitida, é escolhida pelo contexto e tema. */
  variant?: LogoVariant
  /**
   * `canvas`: sobre o canvas do tema (principal no claro, negativo no escuro).
   * `editorial`: sobre a superfície editorial (mono claro sobre Brasa no tema claro;
   * negativo sobre Carvão no tema escuro).
   */
  context?: LogoContext
  /** Altura em px; a largura segue a proporção oficial (755 × 205). */
  height?: number
}

export function selectLogoVariant(context: LogoContext, theme: 'light' | 'dark'): LogoVariant {
  if (context === 'editorial') return theme === 'dark' ? 'negativo' : 'monoClaro'
  return theme === 'dark' ? 'negativo' : 'principal'
}

/** Wordmark oficial da BRASEA. Usa somente os arquivos de `assets/brand/`; nunca redesenhado. */
export function Logo({
  variant,
  context = 'canvas',
  height = 40,
  alt = 'BRASEA',
  ...props
}: LogoProps) {
  const { resolvedTheme } = useTheme()
  const selected = variant ?? selectLogoVariant(context, resolvedTheme)
  const width = Math.round((height * LOGO_VIEWBOX.width) / LOGO_VIEWBOX.height)
  return (
    <img
      src={logos[selected]}
      alt={alt}
      width={width}
      height={height}
      data-logo-variant={selected}
      draggable={false}
      {...props}
    />
  )
}
