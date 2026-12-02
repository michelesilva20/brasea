import { useState } from 'react'
import { ImageIcon } from 'lucide-react'
import { cn } from '@brasea/ui'

/** Caminho esperado da fotografia oficial (ver `assets/photography/README.md`). */
export const GASTRONOMIC_IMAGE_EXPECTED_PATH =
  'assets/photography/authentication-gastronomic-editorial.webp'

/** Resolve a fotografia em tempo de build: se o arquivo não existir, o resultado é vazio. */
const bundled = import.meta.glob(
  '../../../../../../assets/photography/authentication-gastronomic-editorial.{webp,avif,jpg}',
  { eager: true, query: '?url', import: 'default' },
) as Record<string, string>

const BUNDLED_SRC = Object.values(bundled)[0]

export interface GastronomicImageProps {
  /** Substitui a fotografia empacotada (testes e Storybook); `null` força o placeholder. */
  src?: string | null | undefined
  className?: string
}

/**
 * Fotografia gastronômica editorial. Decorativa (`alt=""`, oculta de leitores de tela), com
 * enquadramento `object-cover`, reserva de proporção pelo contêiner e fallback: quando o arquivo
 * não existe ou falha ao carregar, exibe um placeholder local claramente identificado como
 * pendência (nunca apresentado como resultado final).
 */
export function GastronomicImage({ src, className }: GastronomicImageProps) {
  const [failed, setFailed] = useState(false)
  const resolved = src === undefined ? BUNDLED_SRC : (src ?? undefined)
  const showImage = Boolean(resolved) && !failed

  return (
    <div
      aria-hidden="true"
      data-testid="gastronomic-image"
      data-photo-state={showImage ? 'image' : 'placeholder'}
      className={cn('size-full overflow-hidden bg-elevated', className)}
    >
      {showImage ? (
        <img
          src={resolved}
          alt=""
          decoding="async"
          fetchPriority="high"
          draggable={false}
          onError={() => setFailed(true)}
          className="size-full object-cover object-[50%_58%]"
        />
      ) : (
        <div className="flex size-full flex-col items-center justify-center gap-2 p-4 text-center text-fg-muted">
          <ImageIcon size={28} strokeWidth={1.5} />
          <p className="m-0 text-sm font-semibold">Fotografia editorial pendente</p>
          <p className="m-0 text-xs max-sm:hidden">{GASTRONOMIC_IMAGE_EXPECTED_PATH}</p>
        </div>
      )}
    </div>
  )
}
