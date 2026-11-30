import { Heading, Logo, Text } from '@brasea/ui'
import { BloomMark, PetalShape } from './BloomMark.tsx'

export function WorkspaceHero({
  name,
  organization,
  unit,
  role,
}: {
  name: string
  organization?: string
  unit?: string
  role?: string
}) {
  return (
    <section
      aria-labelledby="workspace-greeting"
      className="relative overflow-hidden rounded-panels border border-line bg-surface px-5 py-5 sm:px-7"
    >
      <span
        aria-hidden="true"
        className="pointer-events-none absolute -top-8 -right-2 opacity-25 sm:opacity-40"
      >
        <BloomMark size={112} />
      </span>
      <span
        aria-hidden="true"
        className="pointer-events-none absolute right-24 bottom-0 hidden h-16 w-16 text-primary/20 sm:block"
      >
        <PetalShape rotation={18} className="h-full w-full" />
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
          {role ? ` Vínculo de ${role}.` : ' O vínculo ainda está sendo confirmado.'} Este é o ponto
          de entrada da operação.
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
