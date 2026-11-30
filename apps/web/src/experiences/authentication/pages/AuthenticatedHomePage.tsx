import { Heading, Text } from '@brasea/ui'
import { Link } from 'react-router'
import { useBusiness } from '../../organization/BusinessProvider.tsx'
import type { BusinessRole } from '../../organization/business.ts'

const roleNames: Record<BusinessRole, string> = {
  OWNER: 'proprietário',
  MANAGER: 'gestor',
  CASHIER: 'caixa',
  KITCHEN: 'cozinha',
}

export function AuthenticatedHomePage() {
  const business = useBusiness()
  const organization =
    business.organizations.status === 'ready'
      ? business.organizations.items.find((item) => item.id === business.organizationId)
      : undefined
  const unit =
    business.units.status === 'ready'
      ? business.units.items.find((item) => item.id === business.unitId)
      : undefined
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-3xl flex-col justify-center gap-8 px-6">
      <div className="flex flex-col gap-3">
        <Text variant="overline">BRASEA / Sessão</Text>
        <Heading as="h1" size="title">
          Sessão iniciada.
        </Heading>
        {organization ? (
          <Text>
            {organization.displayName}
            {unit ? ` · ${unit.displayName}` : ''}.
            {business.access.status === 'ready'
              ? ` O vínculo ativo é de ${roleNames[business.access.role]}.`
              : ' O vínculo ainda está sendo confirmado.'}{' '}
            Gestão, ponto de venda, cozinha e Bloom ainda não estão disponíveis.
          </Text>
        ) : (
          <Text>
            O contexto empresarial ainda não está disponível. A autenticação não autoriza uma
            organização, uma unidade nem os módulos de operação.
          </Text>
        )}
        {!organization ? (
          <Link
            to="/app/onboarding"
            className="brasea-halo-focus w-fit rounded-full text-sm font-medium text-primary"
          >
            Abrir onboarding
          </Link>
        ) : null}
        <Link
          to="/app/account"
          className="brasea-halo-focus w-fit rounded-full text-sm font-medium text-primary"
        >
          Minha conta
        </Link>
      </div>
    </main>
  )
}
