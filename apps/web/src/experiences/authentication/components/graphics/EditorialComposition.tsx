import { useReducedMotion } from 'motion/react'
import * as m from 'motion/react-m'
import {
  BLOOM_PETAL_PATH,
  BLOOM_ROTATIONS,
  BLOOM_SCALE,
  LAYER_RECT,
  LAYER_STEPS,
  RHYTHM_PATHS,
  SIGNAL_CENTER,
  SIGNAL_CORE_RADIUS,
  SIGNAL_RADII,
  TILE_PATH,
  TILE_TRANSFORMS,
} from './geometry.ts'

/**
 * Composição gráfica proprietária (Kinetic Geometry): Rhythm, Signals, Layers, Tiles e Bloom.
 * Usa a geometria oficial dos SVGs do Creative Assets Kit, recolorida por tokens editoriais.
 * Decorativa: `aria-hidden`. Movimentos contínuos são lentos (CSS) e respeitam
 * `prefers-reduced-motion` e o controle de pausa do painel.
 */
const accent = {
  a: 'var(--brasea-editorial-accent-a)',
  b: 'var(--brasea-editorial-accent-b)',
  c: 'var(--brasea-editorial-accent-c)',
  line: 'var(--brasea-editorial-line)',
}

const ease = [0.16, 1, 0.3, 1] as const

export function EditorialComposition({ className }: { className?: string }) {
  const reduce = useReducedMotion()
  const enter = (delay: number, from: { scale?: number; y?: number; rotate?: number } = {}) =>
    reduce
      ? { initial: false as const }
      : {
          initial: { opacity: 0, ...from },
          animate: { opacity: 1, scale: 1, y: 0, rotate: 0 },
          transition: { duration: 0.9, delay, ease },
        }

  return (
    <svg
      viewBox="0 0 640 640"
      className={className}
      aria-hidden="true"
      focusable="false"
      data-testid="editorial-composition"
      style={{ overflow: 'visible' }}
    >
      {/* Rhythm: curvas que organizam a leitura (revelação por traçado). */}
      <g transform="scale(4)" fill="none">
        {RHYTHM_PATHS.map((d, index) => (
          <m.path
            key={d}
            d={d}
            stroke={index % 2 === 0 ? accent.a : accent.line}
            strokeOpacity={index % 2 === 0 ? 0.85 : 0.55}
            vectorEffect="non-scaling-stroke"
            strokeWidth={1.4}
            initial={reduce ? false : { pathLength: 0, opacity: 0 }}
            animate={{ pathLength: 1, opacity: 1 }}
            transition={{ duration: 1.3, delay: 0.25 + index * 0.07, ease }}
          />
        ))}
      </g>

      {/* Signals: anéis concêntricos que "respiram" ao redor do Bloom. */}
      <m.g
        {...enter(0.2, { scale: 0.9 })}
        style={{ transformBox: 'fill-box', transformOrigin: 'center' }}
      >
        <g
          transform={`translate(330 340) scale(4.4) translate(${-SIGNAL_CENTER} ${-SIGNAL_CENTER})`}
        >
          {SIGNAL_RADII.map((r, index) => (
            <circle
              key={r}
              className="ed-loop ed-ring"
              style={{ ['--i' as string]: index }}
              cx={SIGNAL_CENTER}
              cy={SIGNAL_CENTER}
              r={r}
              fill="none"
              stroke={index % 2 === 0 ? accent.line : accent.a}
              strokeOpacity={index % 2 === 0 ? 0.45 : 0.9}
              strokeWidth={1.6}
              vectorEffect="non-scaling-stroke"
            />
          ))}
          <circle cx={SIGNAL_CENTER} cy={SIGNAL_CENTER} r={SIGNAL_CORE_RADIUS} fill={accent.a} />
        </g>
      </m.g>

      {/* Layers: planos sobrepostos com leve rotação. */}
      <m.g
        className="max-sm:hidden"
        {...enter(0.35, { scale: 0.85, rotate: -12 })}
        style={{ transformBox: 'fill-box', transformOrigin: 'center' }}
      >
        <g transform="translate(372 506) scale(1)">
          <g className="ed-loop ed-layers">
            {LAYER_STEPS.map((step, index) => (
              <rect
                key={index}
                x={LAYER_RECT.x + step.dx}
                y={LAYER_RECT.y + step.dy}
                width={LAYER_RECT.width}
                height={LAYER_RECT.height}
                rx={LAYER_RECT.rx}
                transform={`rotate(${step.rotate} 80 80)`}
                fill={[accent.c, accent.a, accent.b][index]}
              />
            ))}
          </g>
        </g>
      </m.g>

      {/* Tiles: bloco de ladrilhos geométricos (quartos de círculo). */}
      <m.g
        {...enter(0.45, { scale: 0.8, y: 18 })}
        style={{ transformBox: 'fill-box', transformOrigin: 'center' }}
      >
        <g transform="translate(446 28) scale(1.05)">
          <g className="ed-loop ed-tiles">
            <rect width="160" height="160" rx="0" fill={accent.a} />
            {TILE_TRANSFORMS.map((transform, index) => (
              <path
                key={transform}
                d={TILE_PATH}
                transform={transform}
                fill={index % 2 === 0 ? accent.c : accent.b}
              />
            ))}
          </g>
        </g>
      </m.g>

      {/* Bloom: quatro pétalas, protagonista da composição. */}
      <m.g
        {...enter(0.3, { scale: 0.7, rotate: -25 })}
        style={{ transformBox: 'fill-box', transformOrigin: 'center' }}
      >
        <g transform="translate(330 340) scale(3.7)">
          <g className="ed-loop ed-bloom">
            <g transform={`scale(${BLOOM_SCALE})`}>
              {BLOOM_ROTATIONS.map((rotation, index) => (
                <path
                  key={rotation}
                  d={BLOOM_PETAL_PATH}
                  transform={`rotate(${rotation})`}
                  fill={index % 2 === 0 ? accent.b : accent.a}
                />
              ))}
            </g>
          </g>
        </g>
      </m.g>
    </svg>
  )
}
