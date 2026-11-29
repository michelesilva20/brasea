import { createContext, useContext, type ReactNode } from 'react'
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
  /** Atraso em segundos (escalonamento de 50–90 ms entre elementos). */
  delay?: number
  /** Deslocamento inicial em px (12–24). */
  y?: number
  as?: keyof typeof tags
  className?: string
}

/**
 * Revelação por opacidade e deslocamento curto. Executa somente na entrada inicial; em navegações
 * posteriores o conteúdo aparece sem repetir a coreografia. Não bloqueia a interação.
 */
export function Reveal({ children, delay = 0, y = 16, as = 'div', className }: RevealProps) {
  const intro = useContext(IntroContext)
  const Component = tags[as]
  return (
    <Component
      className={className}
      initial={intro ? { opacity: 0, y } : false}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.65, delay, ease: [0.16, 1, 0.3, 1] }}
    >
      {children}
    </Component>
  )
}
