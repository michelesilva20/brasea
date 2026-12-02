import { Suspense, useEffect, useState, type CSSProperties } from 'react'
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
 * Acesso na mesma linguagem da plataforma: canvas quente, um cartão com a fotografia e as
 * pétalas à direita e a marca com o formulário à esquerda. A composição é persistente; só o
 * conteúdo funcional troca entre rotas. Sem sessão e sem rota protegida.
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
            className="ws-canvas relative flex min-h-dvh flex-col overflow-x-clip text-fg"
            style={backdropStyle}
          >
            <div
              aria-hidden="true"
              data-testid="auth-backdrop-shape"
              className="pointer-events-none absolute -top-[var(--auth-shape)] -left-[var(--auth-shape)] -z-10 hidden size-[calc(var(--auth-shape)*2)] rounded-full bg-[color-mix(in_srgb,var(--brasea-color-surface-elevated)_55%,var(--brasea-color-canvas))] sm:block"
            />
            <a
              href="#conteudo"
              className="sr-only focus:not-sr-only focus:fixed focus:top-4 focus:left-4 focus:z-[var(--brasea-z-toast)] focus:rounded-full focus:bg-surface focus:px-4 focus:py-3 focus:text-fg focus:outline-2 focus:outline-focus"
            >
              Ir para o formulário
            </a>
            <div className="absolute top-[clamp(1rem,3.5vh,2rem)] right-[clamp(1rem,3.5vw,3rem)] z-10">
              <ThemeToggle />
            </div>
            <div className="flex flex-1 flex-col px-4 py-16 sm:px-8">
              <div className="auth-panel ws-card relative isolate my-auto flex min-h-[34rem] w-full max-w-[68rem] self-center overflow-hidden max-lg:min-h-0 max-lg:pb-36 lg:h-[42rem]">
                <AuthenticationArtwork className="absolute inset-y-0 right-0 -z-10 w-[62%] max-lg:inset-x-0 max-lg:top-auto max-lg:h-40 max-lg:w-full" />
                <div
                  aria-hidden="true"
                  className="absolute inset-0 -z-10 bg-[linear-gradient(90deg,var(--brasea-color-surface)_46%,transparent_80%)] max-lg:bg-[linear-gradient(180deg,var(--brasea-color-surface)_58%,transparent)]"
                />
                <div className="flex max-h-full w-full max-w-[calc(var(--brasea-form-max-width)+4rem)] flex-col justify-center gap-8 overflow-y-auto px-6 py-10 sm:px-10 lg:px-12 lg:py-14">
                  <AuthenticationBrand />
                  <main id="conteudo" className="min-w-0">
                    <AnimatePresence mode="wait" initial={false}>
                      <m.div
                        key={location.pathname}
                        initial={intro ? false : { opacity: 0, y: 12 }}
                        animate={{ opacity: 1, y: 0 }}
                        exit={{ opacity: 0, y: -8 }}
                        transition={{ duration: 0.28, ease: [0.4, 0, 0.2, 1] }}
                      >
                        <Suspense
                          fallback={
                            <p role="status" className="m-0 text-sm text-fg-muted">
                              Carregando
                            </p>
                          }
                        >
                          {outlet}
                        </Suspense>
                      </m.div>
                    </AnimatePresence>
                  </main>
                </div>
              </div>
            </div>
          </div>
        </IntroContext.Provider>
      </MotionConfig>
    </LazyMotion>
  )
}
