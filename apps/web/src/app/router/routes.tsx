import { Navigate, type RouteObject } from 'react-router'
import { AuthLayout } from '../../experiences/authentication/components/AuthLayout.tsx'
import { ForgotPasswordPage } from '../../experiences/authentication/pages/ForgotPasswordPage.tsx'
import { LoginPage } from '../../experiences/authentication/pages/LoginPage.tsx'
import { NotFoundPage } from '../../experiences/authentication/pages/NotFoundPage.tsx'

/**
 * Rotas da fundação de autenticação. Não há rotas protegidas, Workspace ou módulos:
 * nenhum acesso é simulado.
 */
export const routes: RouteObject[] = [
  { path: '/', element: <Navigate to="/login" replace /> },
  {
    element: <AuthLayout />,
    children: [
      { path: '/login', element: <LoginPage /> },
      { path: '/forgot-password', element: <ForgotPasswordPage /> },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]
