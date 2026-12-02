import { createContext, useContext, type ReactNode } from 'react'
import { useReducedMotion } from 'motion/react'
import * as m from 'motion/react-m'

/** Indica se a entrada inicial (revelação escalonada) está em curso. */
export const IntroContext = createContext(false)

const tags = {
  div: m.div,
  p: m.p,
  span: m.span,
  header: m.header,
  footer: m.footer,
  section: m.section,
} as const

export interface RevealProps {
  children: ReactNode
  /** Atraso em segundos (escalonamento de 40–70 ms entre elementos). */
  delay?: number
  /** Deslocamento inicial em px (8–16). */
  y?: number
  /** Deslocamento horizontal inicial em px (0–12), usado nos campos. */
  x?: number
  /** Duração em segundos. */
  duration?: number
  as?: keyof typeof tags
  className?: string
}

/**
 * Revelação por opacidade e deslocamento curto. Executa somente na entrada inicial; em navegações
 * posteriores o conteúdo aparece sem repetir a coreografia. Com `prefers-reduced-motion`, o
 * conteúdo é exibido de imediato. Não bloqueia a interação.
 */
export function Reveal({
  children,
  delay = 0,
  y = 12,
  x = 0,
  duration = 0.4,
  as = 'div',
  className,
}: RevealProps) {
  const intro = useContext(IntroContext)
  const reduce = useReducedMotion()
  const Component = tags[as]
  return (
    <Component
      className={className}
      initial={intro && !reduce ? { opacity: 0, x, y } : false}
      animate={{ opacity: 1, x: 0, y: 0 }}
      transition={{ duration, delay, ease: [0.16, 1, 0.3, 1] }}
    >
      {children}
    </Component>
  )
}
