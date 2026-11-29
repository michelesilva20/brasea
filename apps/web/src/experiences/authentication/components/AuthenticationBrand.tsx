import { Logo } from '@brasea/ui'
import { Reveal } from './Reveal.tsx'

/**
 * Wordmark oficial acima do formulário. `Logo` escolhe o arquivo do kit conforme o tema
 * (principal no claro, negativo no escuro); nunca há filtro CSS nem reconstrução do lettering.
 */
export function AuthenticationBrand({ className }: { className?: string }) {
  return (
    <header className={className}>
      <Reveal delay={0.3} y={8} duration={0.35}>
        <Logo
          context="canvas"
          height={49}
          alt="BRASEA"
          className="h-auto w-[clamp(8.75rem,13vw,11.25rem)]"
        />
      </Reveal>
    </header>
  )
}
