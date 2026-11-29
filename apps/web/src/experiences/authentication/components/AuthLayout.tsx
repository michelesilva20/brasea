import { useEffect, useState, type CSSProperties } from 'react'
import { useLocation, useOutlet } from 'react-router'
import { AnimatePresence, LazyMotion, MotionConfig, domAnimation } from 'motion/react'
import * as m from 'motion/react-m'
import { ThemeToggle } from '@brasea/ui'
import { AuthenticationArtwork } from './AuthenticationArtwork.tsx'
import { AuthenticationBrand } from './AuthenticationBrand.tsx'
import { IntroContext } from './Reveal.tsx'

/** Raio da forma orgânica de fundo (parcialmente fora da tela, canto superior esquerdo). */
const backdropStyle = { '--auth-shape': 'clamp(11rem, 29vw, 28rem)' } as CSSProperties

/**
 * Layout compartilhado de autenticação: um único canvas contínuo, sem cartões nem divisórias.
 * Grupo esquerdo = fotografia + Signature Petal; grupo direito = marca + formulário. A grade usa
 * áreas nomeadas para manter a ordem de leitura (marca, composição, formulário) em telas
 * estreitas e centralizar o conjunto verticalmente em telas largas. A composição visual
 * (fotografia, pétala, forma de fundo) é persistente: só o conteúdo funcional troca entre rotas.
 */
export function AuthLayout() {
  const location = useLocation()
  const outlet = useOutlet()
  const [intro, setIntro] = useState(true)

  useEffect(() => {
    const timer = window.setTimeout(() => setIntro(false), 1300)
    return () => window.clearTimeout(timer)
  }, [])

  return (
    <LazyMotion features={domAnimation} strict>
      <MotionConfig reducedMotion="user">
        <IntroContext.Provider value={intro}>
          <div
            className="relative isolate min-h-dvh overflow-x-clip bg-canvas text-fg"
            style={backdropStyle}
          >
            <div
              aria-hidden="true"
              data-testid="auth-backdrop-shape"
              className="pointer-events-none absolute -left-[var(--auth-shape)] -top-[var(--auth-shape)] -z-10 hidden size-[calc(var(--auth-shape)*2)] rounded-full bg-[color-mix(in_srgb,var(--brasea-color-surface-elevated)_55%,var(--brasea-color-canvas))] sm:block"
            />
            <a
              href="#conteudo"
              className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-[var(--brasea-z-toast)] focus:rounded-controls focus:bg-surface focus:px-4 focus:py-3 focus:text-fg focus:outline-2 focus:outline-focus"
            >
              Ir para o formulário
            </a>
            <div className="absolute right-[clamp(1rem,3.5vw,3rem)] top-[clamp(1rem,3.5vh,2rem)] z-10">
              <ThemeToggle />
            </div>
            <div className="mx-auto flex min-h-dvh w-full max-w-[90rem] items-center px-[clamp(1.5rem,5vw,5rem)] py-6 lg:py-10">
              <div className="grid w-full min-w-0 grid-cols-1 gap-y-6 sm:gap-y-8 lg:justify-center lg:gap-x-[clamp(4rem,8vw,7.5rem)] lg:gap-y-0 lg:[grid-template-areas:'art_brand'_'art_form'_'art_._'] lg:[grid-template-columns:auto_minmax(0,var(--brasea-form-max-width))] lg:[grid-template-rows:auto_auto_1fr]">
                <AuthenticationBrand className="mx-auto w-full max-w-[var(--brasea-form-max-width)] lg:mx-0 lg:mb-[clamp(1.75rem,4.5vh,3rem)] lg:max-w-none lg:self-start lg:[grid-area:brand]" />
                <AuthenticationArtwork className="mx-auto h-[clamp(8.75rem,24dvh,12.5rem)] w-full max-w-[var(--brasea-form-max-width)] sm:h-[clamp(10rem,24dvh,15rem)] lg:mx-0 lg:h-[clamp(40rem,76dvh,42rem)] lg:max-w-none lg:self-start lg:[aspect-ratio:3/4] lg:[grid-area:art]" />
                <main
                  id="conteudo"
                  className="mx-auto min-w-0 w-full max-w-[var(--brasea-form-max-width)] lg:mx-0 lg:max-w-none lg:self-start lg:[grid-area:form]"
                >
                  <AnimatePresence mode="wait" initial={false}>
                    <m.div
                      key={location.pathname}
                      initial={intro ? false : { opacity: 0, y: 12 }}
                      animate={{ opacity: 1, y: 0 }}
                      exit={{ opacity: 0, y: -8 }}
                      transition={{ duration: 0.28, ease: [0.4, 0, 0.2, 1] }}
                    >
                      {outlet}
                    </m.div>
                  </AnimatePresence>
                </main>
              </div>
            </div>
          </div>
        </IntroContext.Provider>
      </MotionConfig>
    </LazyMotion>
  )
}
