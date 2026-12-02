import { Navigate, Outlet } from 'react-router'
import { useSession } from '../useSession.ts'

export function RequireSession() {
  const session = useSession()
  if (session.status === 'loading') {
    return (
      <div
        role="status"
        aria-live="polite"
        className="grid min-h-dvh place-items-center bg-canvas text-sm text-fg-muted"
      >
        Carregando
      </div>
    )
  }
  if (session.status === 'unauthenticated' || session.status === 'expired') {
    return <Navigate to="/login" replace />
  }
  if (session.status !== 'authenticated') {
    return (
      <main className="grid min-h-dvh place-items-center bg-canvas px-6 text-center">
        <div className="flex max-w-md flex-col gap-3">
          <h1 className="font-display text-3xl text-fg">Não foi possível consultar a sessão.</h1>
          <p className="text-fg-muted">
            O acesso seguro está indisponível neste momento. Tente novamente em instantes.
          </p>
        </div>
      </main>
    )
  }
  return <Outlet context={session} />
}
