import {
  BLOOM_PETAL_PATH,
  BLOOM_ROTATIONS,
} from '../../authentication/components/graphics/geometry.ts'

/**
 * Bloom oficial (quatro pétalas, cores do `assets/creative/svg/bloom.svg`): Brasa nas rotações
 * 0°/180° e Terracota em 90°/270°. Geometria verbatim do kit; apenas reaproveitada.
 */
export function BloomMark({ size = 24, className }: { size?: number; className?: string }) {
  return (
    <svg
      aria-hidden="true"
      focusable="false"
      viewBox="0 0 160 160"
      width={size}
      height={size}
      className={className}
    >
      <g transform="translate(80 80) scale(.85)">
        {BLOOM_ROTATIONS.map((rotation) => (
          <path
            key={rotation}
            d={BLOOM_PETAL_PATH}
            transform={`rotate(${rotation})`}
            fill={
              rotation % 180 === 0 ? 'var(--brasea-color-brasa)' : 'var(--brasea-color-terracota)'
            }
          />
        ))}
      </g>
    </svg>
  )
}

/** Pétala decorativa (uma pétala do Bloom), para composições editoriais. */
export function PetalShape({
  rotation = 90,
  className,
}: {
  rotation?: number
  className?: string
}) {
  return (
    <svg
      aria-hidden="true"
      focusable="false"
      viewBox="-75 -75 150 150"
      className={className}
      overflow="visible"
    >
      <path d={BLOOM_PETAL_PATH} transform={`rotate(${rotation})`} fill="currentColor" />
    </svg>
  )
}
