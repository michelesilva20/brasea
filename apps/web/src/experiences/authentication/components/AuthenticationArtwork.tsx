import { useReducedMotion } from 'motion/react'
import * as m from 'motion/react-m'
import { GastronomicImage } from './GastronomicImage.tsx'
import { SignaturePetal } from './graphics/SignaturePetal.tsx'

const ease = [0.16, 1, 0.3, 1] as const

/**
 * Composição fotográfica: a fotografia é o único protagonista e a Signature Petal é a única
 * assinatura gráfica. Decorativa; entrada única (fade, deslocamento curto e zoom de 1,025 → 1),
 * sem parallax nem movimento contínuo.
 */
export function AuthenticationArtwork({ className }: { className?: string }) {
  const reduce = useReducedMotion()
  return (
    <div className={className} data-testid="authentication-artwork">
      <div className="relative size-full">
        <m.div
          className="size-full overflow-hidden rounded-[clamp(1.5rem,3vw,2.5rem)]"
          initial={reduce ? false : { opacity: 0, y: 14 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.6, ease }}
        >
          <m.div
            className="size-full"
            initial={reduce ? false : { scale: 1.025 }}
            animate={{ scale: 1 }}
            transition={{ duration: 0.9, ease }}
          >
            <GastronomicImage />
          </m.div>
        </m.div>
        <SignaturePetal className="absolute -bottom-3 -right-2 w-[clamp(3.5rem,17vw,4.75rem)] sm:-bottom-4 sm:-right-3 lg:-bottom-[4%] lg:-right-[9%] lg:w-[37%]" />
      </div>
    </div>
  )
}
