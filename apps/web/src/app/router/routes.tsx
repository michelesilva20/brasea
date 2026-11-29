import { Navigate, type RouteObject } from 'react-router'
import { AuthLayout } from '../../experiences/authentication/components/AuthLayout.tsx'
import { ForgotPasswordPage } from '../../experiences/authentication/pages/ForgotPasswordPage.tsx'
import { LoginPage } from '../../experiences/authentication/pages/LoginPage.tsx'
import { WorkspaceLayout } from '../../experiences/workspace/components/WorkspaceLayout.tsx'
import { OverviewPage } from '../../experiences/workspace/pages/OverviewPage.tsx'
import { NotFoundPage } from '../../experiences/authentication/pages/NotFoundPage.tsx'

/**
 * Rotas de autenticação (somente interface) e pré-visualização do layout da plataforma.
 * Não há rotas protegidas nem sessão: /preview/workspace é apenas uma demonstração visual com
 * dados de exemplo, sem ligação com o login (nenhum acesso é simulado).
 */
export const routes: RouteObject[] = [
  { path: '/', element: <Navigate to="/login" replace /> },
  {
    path: '/preview/workspace',
    element: <WorkspaceLayout />,
    children: [{ index: true, element: <OverviewPage /> }],
  },
  {
    element: <AuthLayout />,
    children: [
      { path: '/login', element: <LoginPage /> },
      { path: '/forgot-password', element: <ForgotPasswordPage /> },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]
