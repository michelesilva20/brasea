import { useState } from 'react'
import { Link } from 'react-router'
import { Button, Heading, Input, PageContainer, SectionCard, Text } from '@brasea/ui'
import { useBusiness } from './BusinessProvider.tsx'
import { updateOrganization } from './business.ts'

export function OrganizationSettingsPage() {
  const business = useBusiness()
  const organization =
    business.organizations.status === 'ready'
      ? business.organizations.items.find((item) => item.id === business.organizationId)
      : undefined
  const [name, setName] = useState(organization?.displayName ?? '')
  const [message, setMessage] = useState('')

  if (business.organizations.status === 'ready' && business.organizations.items.length === 0) {
    return (
      <main className="px-6 py-10">
        <Link to="/app/onboarding" className="text-sm font-medium text-primary">
          Criar organização
        </Link>
      </main>
    )
  }

  return (
    <main>
      <PageContainer>
        <Heading as="h1" size="title">
          Empresa
        </Heading>
        <SectionCard title="Identidade">
          {organization ? (
            <form
              className="grid gap-4"
              onSubmit={async (event) => {
                event.preventDefault()
                const result = await updateOrganization(organization, { displayName: name })
                setMessage(
                  result.ok ? 'Empresa atualizada.' : 'Não foi possível atualizar a empresa.',
                )
                if (result.ok) await business.refresh()
              }}
            >
              <Input
                label="Nome da empresa"
                value={name}
                onChange={(event) => setName(event.target.value)}
                required
              />
              <Text variant="muted">
                {organization.businessType} · {organization.countryCode} ·{' '}
                {organization.defaultCurrency}
              </Text>
              <Button type="submit">Salvar</Button>
            </form>
          ) : (
            <Text>Carregando a organização.</Text>
          )}
          {message ? (
            <p role="status" className="m-0 text-sm">
              {message}
            </p>
          ) : null}
          <Link
            to="/app/settings/units"
            className="brasea-halo-focus mt-4 inline-flex text-sm font-medium text-primary"
          >
            Unidades
          </Link>
        </SectionCard>
      </PageContainer>
    </main>
  )
}
