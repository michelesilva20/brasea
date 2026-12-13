import { Link } from 'react-router'
import { Badge, ErrorState } from '@brasea/ui'
import type { ManagementFailure } from '../../api.ts'
import { recipeFailureMessage } from '../recipes-api.ts'

/** Estado da publicação: sem versão, publicada, ou publicada com rascunho pendente. */
export function PublicationBadge({
  currentVersion,
  hasUnpublishedChanges,
}: {
  currentVersion: number | null
  hasUnpublishedChanges: boolean
}) {
  if (currentVersion === null) return <Badge tone="warning">Rascunho, sem versão</Badge>
  if (hasUnpublishedChanges) return <Badge tone="info">v{currentVersion} · rascunho alterado</Badge>
  return <Badge tone="success">v{currentVersion} publicada</Badge>
}

export function RecipeError({
  failure,
  onRetry,
}: {
  failure: ManagementFailure
  onRetry: () => void
}) {
  if (failure.kind === 'expired') {
    return (
      <div className="flex flex-col items-center gap-3 py-8 text-center" role="alert">
        <p className="m-0 font-semibold">Sessão expirada</p>
        <p className="m-0 text-sm text-fg-muted">{recipeFailureMessage(failure)}</p>
        <Link
          className="brasea-halo-focus rounded-full text-sm font-medium text-primary"
          to="/login"
        >
          Entrar de novo
        </Link>
      </div>
    )
  }
  return (
    <ErrorState
      title={
        failure.kind === 'denied'
          ? 'Acesso às fichas técnicas indisponível'
          : failure.kind === 'not-found'
            ? 'Ficha técnica não encontrada'
            : 'Fichas técnicas indisponíveis'
      }
      description={recipeFailureMessage(failure)}
      onRetry={failure.kind === 'denied' || failure.kind === 'not-found' ? undefined : onRetry}
    />
  )
}

const DATE = new Intl.DateTimeFormat('pt-BR', { dateStyle: 'short', timeStyle: 'short' })

export function formatWhen(iso: string | null) {
  if (!iso) return '—'
  const date = new Date(iso)
  return Number.isNaN(date.getTime()) ? '—' : DATE.format(date)
}
