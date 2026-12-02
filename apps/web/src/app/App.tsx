import { useEffect, useState } from 'react'
import { createBrowserRouter, RouterProvider } from 'react-router'
import { icons } from '@brasea/brand-assets'
import { AppProviders } from './providers/AppProviders.tsx'
import { routes } from './router/routes.tsx'

function useBrandIcons() {
  useEffect(() => {
    const link =
      document.querySelector<HTMLLinkElement>('link[rel="icon"]') ?? document.createElement('link')
    link.rel = 'icon'
    link.href = icons.favicon
    document.head.appendChild(link)
    const touch = document.createElement('link')
    touch.rel = 'apple-touch-icon'
    touch.href = icons.icon180
    document.head.appendChild(touch)
    return () => touch.remove()
  }, [])
}

export function App() {
  const [router] = useState(() => createBrowserRouter(routes))
  useBrandIcons()
  return (
    <AppProviders>
      <RouterProvider router={router} />
    </AppProviders>
  )
}
