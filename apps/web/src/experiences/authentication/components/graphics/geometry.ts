/**
 * Geometria oficial extraída verbatim de `assets/creative/svg/*.svg` (Creative Assets Kit v1.0).
 * Os arquivos originais permanecem intactos; aqui os traçados são reorganizados em componentes
 * React para compor e animar a cena. Nenhuma forma foi redesenhada. O teste
 * `geometry.test.ts` confere cada constante contra os SVGs originais.
 */

/** bloom.svg — pétala única; quatro rotações (0, 90, 180, 270) com escala .85 em 160 × 160. */
export const BLOOM_PETAL_PATH = 'M0 0 Q-70 -5 -55 -65 Q8 -65 0 0Z'
export const BLOOM_ROTATIONS = [0, 90, 180, 270] as const
export const BLOOM_SCALE = 0.85

/** signals.svg — anéis concêntricos (centro 80,80) e núcleo. */
export const SIGNAL_RADII = [12, 26, 40, 54, 68] as const
export const SIGNAL_CORE_RADIUS = 6
export const SIGNAL_CENTER = 80

/** tiles.svg — quarto de círculo e transformações de cada ladrilho em 160 × 160. */
export const TILE_PATH = 'M0 0 H80 Q80 80 0 80Z'
export const TILE_TRANSFORMS = [
  'translate(0 0) rotate(0 40 40)',
  'translate(80 0) rotate(90 40 40)',
  'translate(0 80) rotate(180 40 40)',
  'translate(80 80) rotate(270 40 40)',
] as const

/** layers.svg — quadrados arredondados sobrepostos. */
export const LAYER_RECT = { x: 25, y: 25, width: 74, height: 74, rx: 22 } as const
export const LAYER_STEPS = [
  { dx: 0, dy: 0, rotate: 0 },
  { dx: 18, dy: 18, rotate: 16 },
  { dx: 36, dy: 36, rotate: 32 },
] as const

/** rhythm.svg — sete curvas (viewBox 160 × 160). */
export const RHYTHM_PATHS = [
  'M-90 160 C-40 70 50 100 65 0',
  'M-65 160 C-15 70 75 100 90 0',
  'M-40 160 C10 70 100 100 115 0',
  'M-15 160 C35 70 125 100 140 0',
  'M10 160 C60 70 150 100 165 0',
  'M35 160 C85 70 175 100 190 0',
  'M60 160 C110 70 200 100 215 0',
] as const

/** curves.svg — duas formas de curva. */
export const CURVE_PATHS = [
  'M0 0 H160 V160 Q0 160 0 0',
  'M0 160 V80 Q80 80 80 0 H160 Q160 160 0 160',
] as const
