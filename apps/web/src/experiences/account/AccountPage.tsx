import { useState, type FormEvent } from 'react'
import {
  Badge,
  Button,
  ErrorState,
  Input,
  PageContainer,
  PageHeader,
  SectionCard,
  Skeleton,
  Text,
} from '@brasea/ui'
import { useProfile } from './ProfileProvider.tsx'
import { initials } from './profile.ts'

export function AccountPage() {
  const { snapshot, ensure, save, reload } = useProfile()
  const [editing, setEditing] = useState(false)
  const [draft, setDraft] = useState('')
  const [feedback, setFeedback] = useState('')
  const [saving, setSaving] = useState(false)

  if (snapshot.status === 'loading') {
    return (
      <main className="px-4 py-8 sm:px-8">
        <PageContainer>
          <Skeleton className="h-8 w-48" />
          <Skeleton className="h-40 w-full" />
        </PageContainer>
      </main>
    )
  }
  if (snapshot.status === 'missing') {
    return (
      <main className="px-4 py-8 sm:px-8">
        <PageContainer>
          <PageHeader
            title="Minha conta"
            description="Ainda não existe um perfil de negócio para esta identidade."
          />
          <Button type="button" onClick={() => void ensure()}>
            Criar meu perfil
          </Button>
        </PageContainer>
      </main>
    )
  }
  if (snapshot.status === 'expired') {
    return (
      <main className="px-4 py-8 sm:px-8">
        <ErrorState
          title="Sessão expirada."
          description="Entre novamente para consultar o perfil."
        />
      </main>
    )
  }
  if (snapshot.status !== 'ready' && snapshot.status !== 'suspended') {
    return (
      <main className="px-4 py-8 sm:px-8">
        <ErrorState
          title="Não foi possível consultar o perfil."
          description="O gateway ou o identity-service não respondeu."
          onRetry={() => void reload()}
        />
      </main>
    )
  }

  const { profile } = snapshot
  const suspended = snapshot.status === 'suspended'

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (saving) return
    setSaving(true)
    setFeedback('')
    const result = await save(draft)
    setSaving(false)
    if (result.status === 'ready') {
      setEditing(false)
      setFeedback('Nome atualizado.')
      return
    }
    if (result.status === 'conflict') {
      setFeedback('O perfil mudou em outra sessão. Os dados foram recarregados.')
      setEditing(false)
      return
    }
    setFeedback('Não foi possível salvar o nome.')
  }

  return (
    <main className="px-4 py-8 sm:px-8">
      <PageContainer>
        <PageHeader
          eyebrow="BRASEA"
          title="Minha conta"
          description="O nome de apresentação pertence à BRASEA. As credenciais continuam no provedor de identidade."
        />
        <div className="grid gap-5 lg:grid-cols-2">
          <SectionCard title="Identidade">
            <div className="flex items-center gap-4">
              <span
                aria-hidden="true"
                className="grid size-14 place-items-center rounded-full bg-primary text-lg font-semibold text-on-primary"
              >
                {initials(profile.displayName)}
              </span>
              <div>
                <p className="m-0 text-lg font-semibold">{profile.displayName}</p>
                <p className="m-0 text-sm text-fg-muted">
                  {profile.email ?? 'E-mail não informado pelo provedor.'}
                </p>
              </div>
            </div>
            <div className="mt-4 flex flex-wrap gap-2">
              <Badge tone={suspended ? 'warning' : 'brand'}>
                {suspended ? 'Suspenso' : 'Ativo'}
              </Badge>
              {profile.email ? (
                <Badge tone="neutral">
                  {profile.emailVerified ? 'E-mail verificado' : 'E-mail não verificado'}
                </Badge>
              ) : null}
            </div>
          </SectionCard>
          <SectionCard title="Informações pessoais">
            {editing ? (
              <form onSubmit={submit} className="flex flex-col gap-4">
                <Input
                  label="Nome de apresentação"
                  value={draft}
                  errorMessage={
                    draft.trim().length > 0 && draft.trim().length < 2
                      ? 'Use pelo menos 2 caracteres.'
                      : undefined
                  }
                  onChange={(event) => setDraft(event.target.value)}
                />
                <div className="flex gap-3">
                  <Button type="submit" loading={saving} disabled={draft.trim().length < 2}>
                    Salvar
                  </Button>
                  <Button type="button" variant="ghost" onClick={() => setEditing(false)}>
                    Cancelar
                  </Button>
                </div>
              </form>
            ) : (
              <div className="flex flex-col gap-4">
                <Text>Nome de apresentação: {profile.displayName}</Text>
                <Text variant="muted">
                  A senha e o e-mail de autenticação são gerenciados pelo provedor. Esta página não
                  os altera.
                </Text>
                <Button
                  type="button"
                  variant="secondary"
                  disabled={suspended}
                  onClick={() => {
                    setDraft(profile.displayName)
                    setFeedback('')
                    setEditing(true)
                  }}
                >
                  Editar nome
                </Button>
              </div>
            )}
            {feedback ? (
              <p role="status" className="m-0 mt-4 text-sm text-fg">
                {feedback}
              </p>
            ) : null}
          </SectionCard>
          <SectionCard title="Contexto empresarial">
            <Text>Nenhuma organização disponível para este perfil.</Text>
            <Text variant="muted">
              A autenticação e o perfil não autorizam uma unidade nem um módulo operacional.
            </Text>
          </SectionCard>
        </div>
      </PageContainer>
    </main>
  )
}
