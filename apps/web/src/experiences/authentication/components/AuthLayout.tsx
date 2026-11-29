import { useEffect, useState } from 'react'
import { useLocation, useOutlet } from 'react-router'
import { AnimatePresence, LazyMotion, MotionConfig, domAnimation } from 'motion/react'
import * as m from 'motion/react-m'
import { ThemeToggle } from '@brasea/ui'
import { EditorialPanel } from './EditorialPanel.tsx'
import { IntroContext, Reveal } from './Reveal.tsx'

/**
 * Layout compartilhado de autenticação: painel editorial (~55%) e painel funcional (~45%) numa
 * única composição em grade. A transição entre telas preserva o painel editorial e a posição
 * geral do painel funcional (250–350 ms).
 */
export function AuthLayout() {
  const location = useLocation()
  const outlet = useOutlet()
  const [intro, setIntro] = useState(true)

  useEffect(() => {
    const timer = window.setTimeout(() => setIntro(false), 1400)
    return () => window.clearTimeout(timer)
  }, [])

  return (
    <LazyMotion features={domAnimation} strict>
      <MotionConfig reducedMotion="user">
        <IntroContext.Provider value={intro}>
          <div className="grid min-h-dvh grid-cols-1 bg-canvas lg:grid-cols-[55fr_45fr] lg:p-6">
            <a
              href="#conteudo"
              className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-[var(--brasea-z-toast)] focus:rounded-controls focus:bg-surface focus:px-4 focus:py-3 focus:text-fg focus:outline-2 focus:outline-focus"
            >
              Ir para o formulário
            </a>
            <EditorialPanel />
            <main
              id="conteudo"
              className="flex min-w-0 flex-col px-6 pb-10 pt-6 sm:px-10 lg:px-14 lg:py-8"
            >
              <Reveal delay={0.3} className="flex justify-end">
                <ThemeToggle />
              </Reveal>
              <div className="flex flex-1 items-center justify-center py-8 lg:py-4">
                <AnimatePresence mode="wait" initial={false}>
                  <m.div
                    key={location.pathname}
                    className="w-full max-w-[var(--brasea-form-max-width)]"
                    initial={intro ? false : { opacity: 0, y: 12 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={{ opacity: 0, y: -8 }}
                    transition={{ duration: 0.28, ease: [0.4, 0, 0.2, 1] }}
                  >
                    {outlet}
                  </m.div>
                </AnimatePresence>
              </div>
            </main>
          </div>
        </IntroContext.Provider>
      </MotionConfig>
    </LazyMotion>
  )
}
