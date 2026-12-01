import { Link } from 'react-router'
import { ErrorState } from '@brasea/ui'
import { failureMessage, type CatalogFailure } from '../catalog-api.ts'

/** Estado de erro do catálogo. Revogação e sessão expirada não mantêm dados anteriores. */
export function CatalogError({
  failure,
  onRetry,
}: {
  failure: CatalogFailure
  onRetry: () => void
}) {
  if (failure.kind === 'expired') {
    return (
      <div className="flex flex-col items-center gap-3 py-8 text-center" role="alert">
        <p className="m-0 font-semibold">Sessão expirada</p>
        <p className="m-0 text-sm text-fg-muted">{failureMessage(failure)}</p>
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
        failure.kind === 'denied' ? 'Acesso ao catálogo indisponível' : 'Catálogo indisponível'
      }
      description={failureMessage(failure)}
      onRetry={failure.kind === 'denied' ? undefined : onRetry}
    />
  )
}
