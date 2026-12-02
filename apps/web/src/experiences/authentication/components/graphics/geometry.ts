/**
 * Geometria oficial usada pela assinatura visual da autenticação, extraída verbatim de
 * `assets/creative/svg/bloom.svg` (Creative Assets Kit v1.0). O arquivo original permanece
 * intacto. A "Signature Petal" é UMA pétala do Bloom (rotação 90°), nunca a composição de
 * quatro pétalas. O teste `geometry.test.ts` confere as constantes contra o SVG original.
 */

/** Traçado da pétala do Bloom (viewBox 160 × 160, origem no centro da flor). */
export const BLOOM_PETAL_PATH = 'M0 0 Q-70 -5 -55 -65 Q8 -65 0 0Z'

/** Rotações usadas pelo Bloom oficial. */
export const BLOOM_ROTATIONS = [0, 90, 180, 270] as const

/** Rotação da pétala de assinatura: pontas em baixo à esquerda e no alto à direita. */
export const SIGNATURE_PETAL_ROTATION = 90

/** Caixa delimitadora da pétala após a rotação (calculada a partir das curvas quadráticas). */
export const SIGNATURE_PETAL_VIEWBOX = '-1 -59 67 61'
