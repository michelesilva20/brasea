import { useState } from 'react'
import { Button, Heading, Input, PageContainer, SectionCard, Text } from '@brasea/ui'
import { useBusiness } from './BusinessProvider.tsx'
import { createUnit, newIdempotencyKey, updateUnit } from './business.ts'

export function UnitsPage() {
  const business = useBusiness()
  const [name, setName] = useState('')
  const [city, setCity] = useState('')
  const [timeZone, setTimeZone] = useState('America/Sao_Paulo')
  const [key] = useState(newIdempotencyKey)
  const [message, setMessage] = useState('')
  const units = business.units.status === 'ready' ? business.units.items : []

  return (
    <main>
      <PageContainer>
        <Heading as="h1" size="title">
          Unidades
        </Heading>
        {business.units.status === 'error' ? (
          <Text>Não foi possível consultar as unidades.</Text>
        ) : null}
        {business.units.status === 'ready' && units.length === 0 ? (
          <Text>Nenhuma unidade disponível.</Text>
        ) : null}
        <div className="grid gap-3">
          {units.map((unit) => (
            <SectionCard key={unit.id} title={unit.displayName}>
              <Text variant="muted">
                {unit.city ?? 'Sem cidade'} · {unit.timeZone}
              </Text>
              <UnitEditor
                initial={unit.displayName}
                onSave={async (displayName) => {
                  const result = await updateUnit(unit, { displayName })
                  setMessage(
                    result.ok ? 'Unidade atualizada.' : 'Não foi possível atualizar a unidade.',
                  )
                  if (result.ok) await business.refresh()
                }}
              />
            </SectionCard>
          ))}
        </div>
        <SectionCard title="Nova unidade">
          <form
            className="grid gap-4"
            onSubmit={async (event) => {
              event.preventDefault()
              if (!business.organizationId) return
              const result = await createUnit(
                business.organizationId,
                { displayName: name, city, timeZone },
                key,
              )
              setMessage(result.ok ? 'Unidade criada.' : 'Não foi possível criar a unidade.')
              if (result.ok) await business.refresh()
            }}
          >
            <Input
              label="Nome da unidade"
              value={name}
              onChange={(event) => setName(event.target.value)}
              required
            />
            <Input
              label="Cidade"
              value={city}
              onChange={(event) => setCity(event.target.value)}
              showOptional
            />
            <Input
              label="Fuso horário"
              value={timeZone}
              onChange={(event) => setTimeZone(event.target.value)}
              required
            />
            <Button type="submit">Cadastrar unidade</Button>
          </form>
        </SectionCard>
        {message ? (
          <p role="status" className="m-0 text-sm">
            {message}
          </p>
        ) : null}
      </PageContainer>
    </main>
  )
}

function UnitEditor({
  initial,
  onSave,
}: {
  initial: string
  onSave: (name: string) => Promise<void>
}) {
  const [name, setName] = useState(initial)
  return (
    <form
      className="mt-3 grid gap-3"
      onSubmit={async (event) => {
        event.preventDefault()
        await onSave(name)
      }}
    >
      <Input
        label="Nome da unidade"
        value={name}
        onChange={(event) => setName(event.target.value)}
        required
      />
      <Button type="submit">Salvar unidade</Button>
    </form>
  )
}
