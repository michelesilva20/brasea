import { Heading, Text } from '@brasea/ui'
import { GastronomicImage } from '../../authentication/components/GastronomicImage.tsx'
import { PetalShape } from './BloomMark.tsx'

/**
 * Saudação da área autenticada no desenho aprovado da Visão geral: texto à esquerda,
 * fotografia gastronômica e pétalas à direita. Nome, organização, unidade e vínculo são reais.
 */
export function WorkspaceHero({
  name,
  organization,
  unit,
  membership,
}: {
  name: string
  organization?: string
  unit?: string
  membership?: string
}) {
  return (
    <section
      aria-labelledby="workspace-greeting"
      className="ws-card relative isolate flex min-h-[15rem] overflow-hidden max-sm:pb-32"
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
          {organization ? `${organization}${unit ? ` / ${unit}` : ''}` : 'Workspace'}
        </Text>
        <Heading as="h1" id="workspace-greeting" size="title">
          Olá, {name}.
        </Heading>
        {organization ? (
          <Text variant="lead" className="m-0 max-w-md">
            {membership ? `Vínculo de ${membership}.` : 'O vínculo ainda está sendo confirmado.'}{' '}
            Este é o ponto de entrada da operação.
          </Text>
        ) : (
          <Text className="m-0 max-w-md">
            O contexto empresarial ainda não está disponível. A autenticação não autoriza uma
            organização, uma unidade nem os módulos de operação.
          </Text>
        )}
      </div>
    </section>
  )
}
