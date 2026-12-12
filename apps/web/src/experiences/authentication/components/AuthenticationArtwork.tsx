import { BLOOM_PETAL_PATH } from './graphics/geometry.ts'
import { GastronomicImage } from './GastronomicImage.tsx'
import { SignaturePetal } from './graphics/SignaturePetal.tsx'

/** Pétala decorativa (o mesmo traçado oficial), no mesmo uso da Visão geral. */
function DecorPetal({ rotation, className }: { rotation: number; className?: string }) {
  return (
    <svg aria-hidden="true" focusable="false" viewBox="-75 -75 150 150" className={className}>
      <path d={BLOOM_PETAL_PATH} transform={`rotate(${rotation})`} fill="currentColor" />
    </svg>
  )
}

/**
 * Fotografia do acesso, no mesmo enquadramento da saudação da plataforma: a imagem entra pela
 * direita com fade, pétalas do Bloom por cima e a Signature Petal no canto. Decorativa.
 */
export function AuthenticationArtwork({ className }: { className?: string }) {
  return (
    <div className={className} data-testid="authentication-artwork">
      <div className="auth-art-photo absolute inset-0">
        <GastronomicImage className="bg-transparent" />
      </div>
      <DecorPetal
        rotation={90}
        className="pointer-events-none absolute -top-8 -right-6 hidden size-52 text-terracota drop-shadow-[0_18px_30px_color-mix(in_srgb,var(--brasea-color-brasa)_35%,transparent)] lg:block"
      />
      <DecorPetal
        rotation={0}
        className="pointer-events-none absolute -right-16 bottom-6 hidden size-36 text-brasa/90 lg:block"
      />
      <SignaturePetal className="absolute -right-1 -bottom-1 w-24 lg:-right-[6%] lg:-bottom-[4%] lg:w-[34%]" />
      <div className="auth-art-caption relative z-10">
        <p>Before the Service</p>
        <p>Todo grande serviço começa aqui.</p>
      </div>
    </div>
  )
}
