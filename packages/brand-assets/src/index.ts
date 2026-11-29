/**
 * Assets oficiais da marca BRASEA.
 *
 * Os arquivos permanecem em `assets/brand/` (não são copiados nem alterados). Este módulo apenas
 * os referencia para que o bundler os emita. Não redesenhar, redimensionar o desenho ou converter
 * raster em vetor. Os SVGs são vetorização por contornos da prancha aprovada (ver
 * `assets/brand/LEIA-ME.txt`).
 *
 * Regra de uso:
 *  - `principal`: sobre Creme/fundo claro (Carvão + Terracota).
 *  - `negativo`: sobre Carvão/fundo escuro (Creme + Terracota).
 *  - `monoClaro`: aplicação monocromática Creme (por exemplo sobre Brasa).
 *  - `monoEscuro`: aplicação monocromática Carvão.
 */
import logoPrincipal from '../../../assets/brand/brasea-logo-principal.svg'
import logoNegativo from '../../../assets/brand/brasea-logo-negativo.svg'
import logoMonoClaro from '../../../assets/brand/brasea-logo-mono-claro.svg'
import logoMonoEscuro from '../../../assets/brand/brasea-logo-mono-escuro.svg'
import monogramaPrincipal from '../../../assets/brand/brasea-monograma-principal.svg'
import monogramaNegativo from '../../../assets/brand/brasea-monograma-negativo.svg'
import monogramaMonoClaro from '../../../assets/brand/brasea-monograma-mono-claro.svg'
import monogramaMonoEscuro from '../../../assets/brand/brasea-monograma-mono-escuro.svg'
import favicon from '../../../assets/brand/favicon.ico'
import icon32 from '../../../assets/brand/brasea-icon-32.png'
import icon180 from '../../../assets/brand/brasea-icon-180.png'

export type LogoVariant = 'principal' | 'negativo' | 'monoClaro' | 'monoEscuro'

/** Proporção oficial do wordmark (viewBox 755 × 205). */
export const LOGO_VIEWBOX = { width: 755, height: 205 } as const
/** Proporção oficial do monograma (viewBox 171 × 224). */
export const MONOGRAM_VIEWBOX = { width: 171, height: 224 } as const

export const logos: Record<LogoVariant, string> = {
  principal: logoPrincipal,
  negativo: logoNegativo,
  monoClaro: logoMonoClaro,
  monoEscuro: logoMonoEscuro,
}

export const monograms: Record<LogoVariant, string> = {
  principal: monogramaPrincipal,
  negativo: monogramaNegativo,
  monoClaro: monogramaMonoClaro,
  monoEscuro: monogramaMonoEscuro,
}

export const icons = { favicon, icon32, icon180 } as const
