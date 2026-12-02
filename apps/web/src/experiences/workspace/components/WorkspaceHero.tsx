import { Heading, Logo, Text } from '@brasea/ui'
import { BloomMark } from './BloomMark.tsx'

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
      className="relative overflow-hidden rounded-panels border border-line bg-surface px-5 py-5 sm:px-7"
    >
      <span aria-hidden="true" className="pointer-events-none absolute top-4 right-4 opacity-80">
        <BloomMark size={64} />
      </span>
      <Logo height={28} />
      <Text variant="overline" className="mt-4">
        Workspace
      </Text>
      <Heading as="h1" id="workspace-greeting" size="h1" className="mt-1 max-w-3xl">
        Olá, {name}.
      </Heading>
      {organization ? (
        <Text className="mt-2 max-w-2xl">
          {organization}
          {unit ? ` · ${unit}` : ''}.
          {membership ? ` Vínculo de ${membership}.` : ' O vínculo ainda está sendo confirmado.'}{' '}
          Este é o ponto de entrada da operação.
        </Text>
      ) : (
        <Text className="mt-2 max-w-2xl">
          O contexto empresarial ainda não está disponível. A autenticação não autoriza uma
          organização, uma unidade nem os módulos de operação.
        </Text>
      )}
    </section>
  )
}
