import { useEffect } from 'react'
import { ErrorState, MotionReveal, PageContainer, SectionHeader, Text } from '@brasea/ui'
import { Link, useOutletContext } from 'react-router'
import { useProfile } from '../../account/ProfileProvider.tsx'
import type { SessionSnapshot } from '../../authentication/session.ts'
import { useBusiness } from '../../organization/BusinessProvider.tsx'
import type { BusinessRole } from '../../organization/business.ts'
import { peekContinuation, visibleExperiences } from '../catalog.ts'
import { ExperienceCard } from '../components/ExperienceCard.tsx'
import { QuickAction } from '../components/QuickAction.tsx'
import { WorkspaceEmptyState } from '../components/WorkspaceEmptyState.tsx'
import { WorkspaceHero } from '../components/WorkspaceHero.tsx'
import { useWorkspaceCatalog } from '../useWorkspaceCatalog.ts'

const roleNames: Record<BusinessRole, string> = {
  OWNER: 'proprietário',
  MANAGER: 'gestor',
  CASHIER: 'caixa',
  KITCHEN: 'cozinha',
}

const ORGANIZATION_KEY = 'brasea.organization'

export function WorkspacePage() {
  const session = useOutletContext<Extract<SessionSnapshot, { status: 'authenticated' }>>()
  const { snapshot, reload } = useProfile()
  const business = useBusiness()
  const resolved = useWorkspaceCatalog()
  const organizationsReady = business.organizations.status === 'ready'
  const accessPending =
    organizationsReady &&
    Boolean(business.organizationId) &&
    (business.access.status === 'idle' || business.access.status === 'loading')
  const continuationReady =
    business.organizations.status !== 'idle' &&
    business.organizations.status !== 'loading' &&
    !accessPending
  const continuation = continuationReady ? peekContinuation(resolved) : null
  const visible = visibleExperiences(resolved)
  const launcher = visible.filter((item) => item.group === 'launcher')
  const space = visible.filter((item) => item.group === 'space')
  const actions = space.filter(
    (item) => item.availability === 'AVAILABLE' && Boolean(item.destination),
  )
  const organization =
    business.organizations.status === 'ready'
      ? business.organizations.items.find((item) => item.id === business.organizationId)
      : undefined
  const unit =
    business.units.status === 'ready'
      ? business.units.items.find((item) => item.id === business.unitId)
      : undefined
  const name =
    snapshot.status === 'ready' || snapshot.status === 'suspended'
      ? snapshot.profile.displayName
      : session.displayName
  const role = business.access.status === 'ready' ? roleNames[business.access.role] : undefined
  const storedOrganization = window.localStorage.getItem(ORGANIZATION_KEY)
  const revoked =
    business.organizations.status === 'ready' &&
    business.organizations.items.length === 0 &&
    Boolean(storedOrganization)
  const withoutOrganization =
    snapshot.status === 'ready' &&
    business.organizations.status === 'ready' &&
    business.organizations.items.length === 0 &&
    !storedOrganization
  const withoutUnit =
    Boolean(organization) && business.units.status === 'ready' && business.units.items.length === 0

  useEffect(() => {
    if (!continuationReady) return
    const id = window.localStorage.getItem('brasea.workspace.destination')
    if (!id) return
    const allowed = resolved.some((item) => item.id === id && item.availability === 'AVAILABLE')
    if (!allowed) window.localStorage.removeItem('brasea.workspace.destination')
  }, [continuationReady, resolved])

  return (
    <main className="ws-canvas px-4 py-6 sm:px-8">
      <PageContainer>
        <MotionReveal>
          <WorkspaceHero
            name={name}
            organization={organization?.displayName}
            unit={unit?.displayName}
            membership={role}
          />
        </MotionReveal>

        {snapshot.status === 'suspended' ? (
          <Text role="status">O perfil está suspenso. A operação permanece indisponível.</Text>
        ) : null}
        {snapshot.status === 'missing' ? (
          <Text role="status">
            O perfil ainda não foi provisionado.{' '}
            <Link to="/app/account" className="brasea-halo-focus rounded-full text-primary">
              Completar em Minha conta
            </Link>
          </Text>
        ) : null}
        {snapshot.status === 'unavailable' || snapshot.status === 'error' ? (
          <ErrorState
            title="Não foi possível consultar a identidade."
            description="As permissões anteriores não são reutilizadas."
            onRetry={() => void reload()}
          />
        ) : null}
        {business.organizations.status === 'expired' || business.access.status === 'expired' ? (
          <Text role="status">
            A sessão expirou.{' '}
            <Link to="/login" className="brasea-halo-focus rounded-full font-medium text-primary">
              Entrar novamente
            </Link>
          </Text>
        ) : null}
        {business.organizations.status === 'error' ? (
          <ErrorState
            title="Não foi possível consultar a organização."
            description="O gateway ou a identidade não confirmaram o contexto."
            onRetry={() => void business.refresh()}
          />
        ) : null}
        {business.access.status === 'denied' || revoked ? (
          <WorkspaceEmptyState
            title="Acesso indisponível"
            description="Esta área não faz parte do vínculo atual."
          />
        ) : null}
        {withoutOrganization ? (
          <WorkspaceEmptyState
            title="Nenhuma organização"
            description="Crie a empresa para escolher a unidade e as experiências autorizadas."
            action={
              <Link
                to="/app/onboarding"
                className="brasea-halo-focus rounded-full text-sm font-medium text-primary"
              >
                Abrir onboarding
              </Link>
            }
          />
        ) : null}
        {withoutUnit ? <Text role="status">Nenhuma unidade autorizada neste vínculo.</Text> : null}
        {business.access.status === 'error' && organization ? (
          <ErrorState
            title="Não foi possível confirmar o vínculo desta organização."
            description="Selecione outro contexto autorizado, quando existir."
            onRetry={() => void business.refresh()}
          />
        ) : null}

        {continuation?.destination ? (
          <section className="flex flex-col gap-3">
            <SectionHeader title="Continuar" />
            <QuickAction to={continuation.destination} experienceId={continuation.id}>
              {continuation.displayName}
            </QuickAction>
          </section>
        ) : null}

        {actions.length > 0 ? (
          <section className="flex flex-col gap-3">
            <SectionHeader title="Ações rápidas" />
            <div className="flex flex-wrap gap-2">
              {actions.map((item, index) =>
                item.destination ? (
                  <MotionReveal key={item.id} delay={index * 70}>
                    <QuickAction to={item.destination} experienceId={item.id}>
                      {item.displayName}
                    </QuickAction>
                  </MotionReveal>
                ) : null,
              )}
            </div>
          </section>
        ) : null}

        {launcher.length > 0 ? (
          <section className="flex flex-col gap-3">
            <SectionHeader title="Experiências" />
            <div className="grid gap-3 [grid-template-columns:repeat(auto-fit,minmax(min(100%,16rem),1fr))]">
              {launcher.map((item, index) => (
                <MotionReveal key={item.id} delay={index * 70} className="h-full">
                  <ExperienceCard experience={item} />
                </MotionReveal>
              ))}
            </div>
          </section>
        ) : null}

        {space.length > 0 && snapshot.status !== 'suspended' ? (
          <section className="flex flex-col gap-3">
            <SectionHeader title="Seu espaço de trabalho" />
            <div className="grid gap-3 [grid-template-columns:repeat(auto-fit,minmax(min(100%,16rem),1fr))]">
              {space.map((item, index) => (
                <MotionReveal key={item.id} delay={index * 70} className="h-full">
                  <ExperienceCard experience={item} />
                </MotionReveal>
              ))}
            </div>
          </section>
        ) : null}
      </PageContainer>
    </main>
  )
}
