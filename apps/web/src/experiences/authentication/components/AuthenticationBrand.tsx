import { Logo } from '@brasea/ui'
import { Reveal } from './Reveal.tsx'

/**
 * Wordmark oficial acima do formulário. `Logo` escolhe o arquivo do kit conforme o tema
 * (principal no claro, negativo no escuro); nunca há filtro CSS nem reconstrução do lettering.
 */
export function AuthenticationBrand({ className }: { className?: string }) {
  return (
    <header className={className}>
      <Reveal delay={0.08} y={6} duration={0.42}>
        <Logo context="canvas" height={36} alt="BRASEA" className="h-auto w-[8.25rem]" />
      </Reveal>
    </header>
  )
}
