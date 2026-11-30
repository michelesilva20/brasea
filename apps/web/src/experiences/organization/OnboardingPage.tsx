import { useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import {
  Coffee,
  Croissant,
  Pizza,
  Sandwich,
  Store,
  Truck,
  Utensils,
  Wine,
  type LucideIcon,
} from 'lucide-react'
import { Heading, Input, Text, Wizard, type WizardStep } from '@brasea/ui'
import { useBusiness } from './BusinessProvider.tsx'
import {
  BUSINESS_TYPES,
  createOrganization,
  newIdempotencyKey,
  type OnboardingDraft,
} from './business.ts'

const ICONS: Record<string, LucideIcon> = {
  RESTAURANT: Utensils,
  BURGER_SHOP: Sandwich,
  PIZZERIA: Pizza,
  CAFE: Coffee,
  BAKERY: Croissant,
  BAR: Wine,
  FOOD_TRUCK: Truck,
  DELIVERY_ONLY: Store,
  OTHER: Store,
}

const initial: OnboardingDraft = {
  displayName: '',
  countryCode: 'BR',
  defaultCurrency: 'BRL',
  businessType: '',
  unitName: '',
  city: '',
  timeZone: 'America/Sao_Paulo',
}

export function OnboardingPage() {
  const navigate = useNavigate()
  const business = useBusiness()
  const key = useRef(newIdempotencyKey())
  const [failure, setFailure] = useState('')

  const steps: WizardStep<OnboardingDraft>[] = [
    {
      id: 'company',
      title: 'Empresa',
      validate: (values) =>
        values.displayName.trim().length < 2 ? 'Informe o nome da empresa.' : null,
      content: ({ values, patch }) => (
        <div className="grid gap-4">
          <Input
            label="Nome da empresa"
            value={values.displayName}
            onChange={(event) => patch({ displayName: event.target.value })}
            required
          />
          <Input
            label="País"
            value={values.countryCode}
            onChange={(event) => patch({ countryCode: event.target.value })}
            required
          />
          <Input
            label="Moeda"
            value={values.defaultCurrency}
            onChange={(event) => patch({ defaultCurrency: event.target.value })}
            required
          />
        </div>
      ),
    },
    {
      id: 'segment',
      title: 'Segmento',
      validate: (values) => (values.businessType ? null : 'Escolha o segmento.'),
      content: ({ values, patch }) => (
        <div className="grid gap-3 sm:grid-cols-3">
          {BUSINESS_TYPES.map(([id, label]) => {
            const Icon = ICONS[id] ?? Store
            const selected = values.businessType === id
            return (
              <button
                key={id}
                type="button"
                aria-pressed={selected}
                className={`brasea-halo-focus flex min-h-24 flex-col items-start gap-3 rounded-2xl border p-4 text-left ${selected ? 'border-primary bg-primary-soft' : 'border-border bg-surface'}`}
                onClick={() => patch({ businessType: id })}
              >
                <Icon aria-hidden="true" />
                <span className="text-sm font-medium">{label}</span>
              </button>
            )
          })}
        </div>
      ),
    },
    {
      id: 'unit',
      title: 'Primeira unidade',
      validate: (values) =>
        values.unitName.trim().length < 2 || values.timeZone.trim().length < 3
          ? 'Informe o nome e o fuso horário da unidade.'
          : null,
      content: ({ values, patch }) => (
        <div className="grid gap-4">
          <Input
            label="Nome da unidade"
            value={values.unitName}
            onChange={(event) => patch({ unitName: event.target.value })}
            required
          />
          <Input
            label="Cidade"
            value={values.city}
            onChange={(event) => patch({ city: event.target.value })}
            showOptional
          />
          <Input
            label="Fuso horário"
            value={values.timeZone}
            onChange={(event) => patch({ timeZone: event.target.value })}
            required
          />
        </div>
      ),
    },
    {
      id: 'review',
      title: 'Revisão',
      content: ({ values }) => (
        <div className="grid gap-2 text-sm">
          <Text>A pessoa autenticada será vinculada como proprietária.</Text>
          <p className="m-0">{values.displayName}</p>
          <p className="m-0 text-fg-muted">
            {values.businessType} · {values.countryCode} · {values.defaultCurrency}
          </p>
          <p className="m-0">
            {values.unitName}
            {values.city ? ` · ${values.city}` : ''}
          </p>
          <p className="m-0 text-fg-muted">{values.timeZone}</p>
        </div>
      ),
    },
  ]

  return (
    <main className="mx-auto flex w-full max-w-3xl flex-col gap-6 px-6 py-10">
      <div>
        <Text variant="overline">BRASEA / Onboarding</Text>
        <Heading as="h1" size="title">
          Vamos abrir a empresa.
        </Heading>
      </div>
      <Wizard
        steps={steps}
        initialValues={initial}
        completeLabel="Confirmar"
        onComplete={async (values) => {
          setFailure('')
          const result = await createOrganization(values, key.current)
          if (!result.ok) {
            setFailure(
              result.status === 'expired'
                ? 'A sessão expirou.'
                : 'Não foi possível criar a organização.',
            )
            return
          }
          await business.refresh()
          await navigate('/app/workspace')
        }}
      />
      {failure ? (
        <p role="alert" className="m-0 text-sm text-danger">
          {failure}
        </p>
      ) : null}
    </main>
  )
}
