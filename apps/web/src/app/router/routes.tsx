import { lazy, Suspense } from 'react'
import { Navigate, type RouteObject } from 'react-router'
import { navigation } from '../../shared/navigation/registry.ts'

const AuthLayout = lazy(() =>
  import('../../experiences/authentication/components/AuthLayout.tsx').then((module) => ({
    default: module.AuthLayout,
  })),
)
const LoginPage = lazy(() =>
  import('../../experiences/authentication/pages/LoginPage.tsx').then((module) => ({
    default: module.LoginPage,
  })),
)
const ForgotPasswordPage = lazy(() =>
  import('../../experiences/authentication/pages/ForgotPasswordPage.tsx').then((module) => ({
    default: module.ForgotPasswordPage,
  })),
)
export function preloadAccessExperience() {
  return Promise.all([
    import('../../experiences/authentication/components/AuthLayout.tsx'),
    import('../../experiences/authentication/pages/LoginPage.tsx'),
    import('../../experiences/authentication/pages/ForgotPasswordPage.tsx'),
    import('../../experiences/authentication/pages/NotFoundPage.tsx'),
  ])
}

const AuthenticatedFrame = lazy(() =>
  import('../../experiences/account/AuthenticatedFrame.tsx').then((module) => ({
    default: module.AuthenticatedFrame,
  })),
)
const AccountPage = lazy(() =>
  import('../../experiences/account/AccountPage.tsx').then((module) => ({
    default: module.AccountPage,
  })),
)
const AuthenticatedHomePage = lazy(() =>
  import('../../experiences/authentication/pages/AuthenticatedHomePage.tsx').then((module) => ({
    default: module.AuthenticatedHomePage,
  })),
)
const OnboardingPage = lazy(() =>
  import('../../experiences/organization/OnboardingPage.tsx').then((module) => ({
    default: module.OnboardingPage,
  })),
)
const OrganizationSettingsPage = lazy(() =>
  import('../../experiences/organization/OrganizationSettingsPage.tsx').then((module) => ({
    default: module.OrganizationSettingsPage,
  })),
)
const UnitsPage = lazy(() =>
  import('../../experiences/organization/UnitsPage.tsx').then((module) => ({
    default: module.UnitsPage,
  })),
)
const TeamPage = lazy(() =>
  import('../../experiences/organization/TeamPage.tsx').then((module) => ({
    default: module.TeamPage,
  })),
)
const ManagementLayout = lazy(() =>
  import('../../experiences/management/ManagementLayout.tsx').then((module) => ({
    default: module.ManagementLayout,
  })),
)
const ManagementIndex = lazy(() =>
  import('../../experiences/management/ManagementLayout.tsx').then((module) => ({
    default: module.ManagementIndex,
  })),
)
const RecipesLayout = lazy(() =>
  import('../../experiences/management/ManagementLayout.tsx').then((module) => ({
    default: module.RecipesLayout,
  })),
)
const RecipesPage = lazy(() =>
  import('../../experiences/management/recipes/pages/RecipesPage.tsx').then((module) => ({
    default: module.RecipesPage,
  })),
)
const RecipeEditorPage = lazy(() =>
  import('../../experiences/management/recipes/pages/RecipeEditorPage.tsx').then((module) => ({
    default: module.RecipeEditorPage,
  })),
)
const IngredientCostsPage = lazy(() =>
  import('../../experiences/management/costs/pages/IngredientCostsPage.tsx').then((module) => ({
    default: module.IngredientCostsPage,
  })),
)
const RecipeCostsPage = lazy(() =>
  import('../../experiences/management/costs/pages/RecipeCostsPage.tsx').then((module) => ({
    default: module.RecipeCostsPage,
  })),
)
const MenuPage = lazy(() =>
  import('../../experiences/management/menu/pages/MenuPage.tsx').then((module) => ({
    default: module.MenuPage,
  })),
)
const IngredientsPage = lazy(() =>
  import('../../experiences/management/ingredients/pages/IngredientsPage.tsx').then((module) => ({
    default: module.IngredientsPage,
  })),
)
const IngredientCategoriesPage = lazy(() =>
  import('../../experiences/management/ingredients/pages/IngredientCategoriesPage.tsx').then(
    (module) => ({ default: module.IngredientCategoriesPage }),
  ),
)
const InventoryPage = lazy(() =>
  import('../../experiences/management/inventory/pages/InventoryPage.tsx').then((module) => ({
    default: module.InventoryPage,
  })),
)
const MovementsPage = lazy(() =>
  import('../../experiences/management/inventory/pages/MovementsPage.tsx').then((module) => ({
    default: module.MovementsPage,
  })),
)
const ProductsPage = lazy(() =>
  import('../../experiences/management/pages/ProductsPage.tsx').then((module) => ({
    default: module.ProductsPage,
  })),
)
const CategoriesPage = lazy(() =>
  import('../../experiences/management/pages/CategoriesPage.tsx').then((module) => ({
    default: module.CategoriesPage,
  })),
)
const AccessGate = lazy(() =>
  import('../../experiences/organization/AccessGate.tsx').then((module) => ({
    default: module.AccessGate,
  })),
)
const RequireSession = lazy(() =>
  import('../../experiences/authentication/components/RequireSession.tsx').then((module) => ({
    default: module.RequireSession,
  })),
)
const NotFoundPage = lazy(() =>
  import('../../experiences/authentication/pages/NotFoundPage.tsx').then((module) => ({
    default: module.NotFoundPage,
  })),
)
const ApplicationShell = lazy(() =>
  import('../../experiences/workspace/components/ApplicationShell.tsx').then((module) => ({
    default: module.ApplicationShell,
  })),
)
const OverviewPage = lazy(() =>
  import('../../experiences/workspace/pages/OverviewPage.tsx').then((module) => ({
    default: module.OverviewPage,
  })),
)
const PreviewModulePage = lazy(() =>
  import('../../experiences/workspace/pages/PreviewModulePage.tsx').then((module) => ({
    default: module.PreviewModulePage,
  })),
)

function RouteFallback() {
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

/**
 * `/login` inicia o fluxo OIDC. `/app` exige sessão real.
 * `/preview/*` permanece demonstração e não usa a sessão autenticada.
 */
export const routes: RouteObject[] = [
  { path: '/', element: <Navigate to="/login" replace /> },
  {
    path: '/app',
    element: (
      <Suspense fallback={<RouteFallback />}>
        <RequireSession />
      </Suspense>
    ),
    children: [
      {
        element: <AuthenticatedFrame />,
        children: [
          { index: true, element: <Navigate to="/app/workspace" replace /> },
          { path: 'workspace', element: <AuthenticatedHomePage /> },
          { path: 'account', element: <AccountPage /> },
          { path: 'onboarding', element: <OnboardingPage /> },
          {
            path: 'settings/organization',
            element: (
              <AccessGate permission="organization.update">
                <OrganizationSettingsPage />
              </AccessGate>
            ),
          },
          {
            path: 'settings/units',
            element: (
              <AccessGate permission="unit.create">
                <UnitsPage />
              </AccessGate>
            ),
          },
          {
            path: 'management/recipes',
            element: <RecipesLayout />,
            children: [
              { index: true, element: <RecipesPage /> },
              {
                path: 'new',
                element: (
                  <AccessGate permission="recipes.manage">
                    <RecipeEditorPage />
                  </AccessGate>
                ),
              },
              { path: ':recipeId', element: <RecipeEditorPage /> },
            ],
          },
          {
            path: 'management',
            element: <ManagementLayout />,
            children: [
              { index: true, element: <ManagementIndex /> },
              {
                path: 'menu',
                element: (
                  <AccessGate permission="menu.read">
                    <MenuPage />
                  </AccessGate>
                ),
              },
              {
                path: 'costs',
                element: (
                  <AccessGate permission="costs.read">
                    <IngredientCostsPage />
                  </AccessGate>
                ),
              },
              {
                path: 'costs/recipes',
                element: (
                  <AccessGate permission="costs.read">
                    <RecipeCostsPage />
                  </AccessGate>
                ),
              },
              {
                path: 'products',
                element: (
                  <AccessGate permission="catalog.read">
                    <ProductsPage />
                  </AccessGate>
                ),
              },
              {
                path: 'categories',
                element: (
                  <AccessGate permission="catalog.read">
                    <CategoriesPage />
                  </AccessGate>
                ),
              },
              {
                path: 'ingredients',
                element: (
                  <AccessGate permission="ingredients.read">
                    <IngredientsPage />
                  </AccessGate>
                ),
              },
              {
                path: 'ingredient-categories',
                element: (
                  <AccessGate permission="ingredients.read">
                    <IngredientCategoriesPage />
                  </AccessGate>
                ),
              },
              {
                path: 'inventory',
                element: (
                  <AccessGate permission="inventory.read">
                    <InventoryPage />
                  </AccessGate>
                ),
              },
              {
                path: 'inventory/movements',
                element: (
                  <AccessGate permission="inventory.read">
                    <MovementsPage />
                  </AccessGate>
                ),
              },
            ],
          },
          {
            path: 'settings/team',
            element: (
              <AccessGate permission="membership.read">
                <TeamPage />
              </AccessGate>
            ),
          },
        ],
      },
    ],
  },
  {
    path: '/preview',
    element: (
      <Suspense fallback={<RouteFallback />}>
        <ApplicationShell />
      </Suspense>
    ),
    children: [
      { index: true, element: <Navigate to="/preview/workspace" replace /> },
      ...navigation.map((item) => ({
        path: item.path.slice('/preview/'.length),
        element: item.id === 'overview' ? <OverviewPage /> : <PreviewModulePage />,
      })),
    ],
  },
  {
    element: (
      <Suspense fallback={<RouteFallback />}>
        <AuthLayout />
      </Suspense>
    ),
    children: [
      { path: '/login', element: <LoginPage /> },
      { path: '/forgot-password', element: <ForgotPasswordPage /> },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]
