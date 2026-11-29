import type { CSSProperties } from 'react'
import { CalendarDays, ChevronDown, Plus } from 'lucide-react'
import { Heading, Text } from '@brasea/ui'
import { GastronomicImage } from '../../authentication/components/GastronomicImage.tsx'
import { unit } from '../data.ts'
import { PetalShape } from './BloomMark.tsx'

/** Saudação editorial: texto à esquerda, fotografia gastronômica e pétalas à direita. */
export function Hero() {
  return (
    <section
      aria-labelledby="ws-greeting"
      className="ws-card ws-rise relative isolate flex min-h-[15rem] overflow-hidden max-sm:pb-32"
      style={{ '--ws-i': 0 } as CSSProperties}
    >
      <div
        aria-hidden="true"
        className="absolute inset-y-0 right-0 -z-10 w-[62%] [mask-image:linear-gradient(to_right,transparent,black_46%)] max-sm:inset-x-0 max-sm:top-auto max-sm:h-36 max-sm:w-full max-sm:[mask-image:linear-gradient(to_top,black_35%,transparent)]"
      >
        <GastronomicImage className="bg-transparent" />
      </div>
      <div
        aria-hidden="true"
        className="absolute inset-0 -z-10 bg-[linear-gradient(90deg,var(--brasea-color-surface)_34%,transparent_80%)] max-sm:hidden"
      />
      <PetalShape
        rotation={90}
        className="pointer-events-none absolute -top-10 -right-8 -z-10 hidden size-56 text-terracota drop-shadow-[0_18px_30px_color-mix(in_srgb,var(--brasea-color-brasa)_35%,transparent)] sm:block"
      />
      <PetalShape
        rotation={0}
        className="pointer-events-none absolute -right-20 bottom-4 -z-10 hidden size-40 text-brasa/90 lg:block"
      />

      <div className="flex max-w-xl flex-col justify-center gap-4 p-7 sm:p-9">
        <Text variant="overline" className="m-0">
          {unit.name} / {unit.place}
        </Text>
        <Heading as="h1" id="ws-greeting" size="title">
          Olá, Helena.
        </Heading>
        <Text variant="lead" className="m-0 max-w-sm">
          Aqui está o panorama da sua operação hoje.
        </Text>
        <div className="mt-1 flex flex-wrap items-center gap-3">
          <span className="inline-flex min-h-11 items-center gap-2.5 rounded-full border border-line bg-surface/85 px-4 text-[0.8125rem] font-medium backdrop-blur">
            <CalendarDays aria-hidden="true" size={16} className="text-primary" />
            Últimos 7 dias
            <ChevronDown aria-hidden="true" size={14} className="text-fg-muted" />
          </span>
          <button
            type="button"
            aria-disabled="true"
            title="Cadastro de produtos indisponível nesta pré-visualização"
            className="brasea-cta brasea-halo-focus inline-flex min-h-11 cursor-default items-center gap-2 rounded-full bg-primary px-5 text-[0.8125rem] font-semibold text-on-primary shadow-[0_14px_24px_-14px_var(--brasea-color-primary)]"
          >
            <Plus aria-hidden="true" size={16} />
            Novo produto
          </button>
        </div>
      </div>
    </section>
  )
}
