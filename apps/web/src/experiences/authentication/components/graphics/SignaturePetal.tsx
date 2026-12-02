import { useReducedMotion } from 'motion/react'
import * as m from 'motion/react-m'
import { BLOOM_PETAL_PATH, SIGNATURE_PETAL_ROTATION, SIGNATURE_PETAL_VIEWBOX } from './geometry.ts'

/**
 * Signature Petal: uma única pétala oficial do Bloom em Terracota, sobreposta ao canto inferior
 * direito da fotografia. Decorativa (oculta de tecnologias assistivas), sem animação contínua:
 * somente uma revelação suave na entrada.
 */
export function SignaturePetal({ className }: { className?: string }) {
  const reduce = useReducedMotion()
  return (
    <m.svg
      aria-hidden="true"
      focusable="false"
      viewBox={SIGNATURE_PETAL_VIEWBOX}
      className={className}
      data-testid="signature-petal"
      initial={reduce ? false : { opacity: 0, scale: 0.86 }}
      animate={{ opacity: 1, scale: 1 }}
      transition={{ duration: 0.5, delay: 0.18, ease: [0.16, 1, 0.3, 1] }}
      style={{ transformBox: 'fill-box', transformOrigin: '30% 70%' }}
    >
      <path
        d={BLOOM_PETAL_PATH}
        transform={`rotate(${SIGNATURE_PETAL_ROTATION})`}
        fill="var(--brasea-color-terracota)"
      />
    </m.svg>
  )
}
