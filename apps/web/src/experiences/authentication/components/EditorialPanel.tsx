import { useState } from 'react'
import { Pause, Play } from 'lucide-react'
import { Logo, Text } from '@brasea/ui'
import { EditorialComposition } from './graphics/EditorialComposition.tsx'
import { Reveal } from './Reveal.tsx'
import '../styles/editorial.css'

/**
 * Painel editorial ("universo editorial"): wordmark oficial, composição gráfica proprietária
 * na parte superior, narrativa ancorada na base e elemento inferior discreto. Decorativo em
 * relação ao formulário.
 */
export function EditorialPanel() {
  const [paused, setPaused] = useState(false)

  return (
    <aside
      aria-label="Apresentação da BRASEA"
      data-motion={paused ? 'paused' : 'running'}
      className="ed-panel relative isolate flex min-h-[19rem] flex-col gap-8 overflow-hidden rounded-b-editorial p-6 sm:min-h-[22rem] sm:p-10 lg:min-h-[calc(100dvh-3rem)] lg:rounded-editorial lg:p-14"
    >
      <EditorialGraphic />

      <header className="relative z-10 flex flex-col items-start gap-3 sm:flex-row sm:flex-wrap sm:items-center sm:gap-x-6">
        <Reveal delay={0.08}>
          <Logo
            context="editorial"
            height={44}
            alt="BRASEA"
            className="h-8 w-auto sm:h-10 lg:h-11"
          />
        </Reveal>
        <Reveal delay={0.14}>
          <p className="m-0 text-[0.6875rem] font-bold uppercase tracking-[0.22em] ed-muted">
            The Food Service OS
          </p>
        </Reveal>
      </header>

      <div className="relative z-10 mt-auto flex max-w-[34rem] flex-col gap-4 sm:gap-5 lg:max-w-[42rem] lg:gap-6">
        <Reveal delay={0.2}>
          <p className="m-0 flex items-center gap-3 text-xs font-bold uppercase tracking-[0.22em]">
            <span aria-hidden="true" className="h-px w-8 bg-current opacity-70 sm:w-12" />
            The Art of Operating
          </p>
        </Reveal>
        <p
          className="m-0 text-[clamp(1.625rem,6.2vw,2.25rem)] leading-[1.06] tracking-[-0.025em] sm:text-[clamp(2rem,5vw,3rem)] lg:text-[clamp(2.5rem,4.1vw,4.25rem)]"
          data-testid="editorial-headline"
        >
          <Reveal as="span" delay={0.26} className="inline-block font-medium">
            Por trás de cada
          </Reveal>{' '}
          <Reveal as="span" delay={0.33} className="inline-block font-medium">
            sabor, existe uma
          </Reveal>{' '}
          <Reveal as="span" delay={0.4} className="inline-block font-extrabold">
            grande operação.
          </Reveal>
        </p>
        <Reveal delay={0.5} className="hidden sm:block">
          <Text className="max-w-[26rem] text-lg font-medium ed-muted lg:text-xl">
            Inteligência e gestão. Em perfeita sintonia.
          </Text>
        </Reveal>
      </div>

      <Reveal
        as="footer"
        delay={0.58}
        className="relative z-10 flex flex-wrap items-center gap-x-6 gap-y-2"
      >
        <span className="flex items-center gap-3 text-xs font-semibold tracking-[0.12em] ed-muted">
          <span aria-hidden="true" className="h-px w-8 bg-current opacity-60" />
          Um produto EMILABS
        </span>
        <button
          type="button"
          onClick={() => setPaused((value) => !value)}
          aria-pressed={paused}
          className="ed-pause inline-flex min-h-11 items-center gap-2 rounded-controls border border-current/50 px-3 text-xs font-semibold hover:bg-white/10 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[var(--brasea-editorial-fg)]"
        >
          {paused ? <Play aria-hidden="true" size={16} /> : <Pause aria-hidden="true" size={16} />}
          {paused ? 'Retomar animação' : 'Pausar animação'}
        </button>
      </Reveal>
    </aside>
  )
}

function EditorialGraphic() {
  return (
    <div
      aria-hidden="true"
      className="pointer-events-none absolute -right-14 -top-12 z-0 size-[13rem] sm:-right-16 sm:-top-14 sm:size-[20rem] lg:-right-[6%] lg:top-[5%] lg:size-[clamp(20rem,60%,38rem)]"
    >
      <EditorialComposition className="size-full" />
    </div>
  )
}
