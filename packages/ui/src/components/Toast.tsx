import { createContext, useContext, useMemo, useState, type ReactNode } from 'react'
import { Alert, type AlertVariant } from './Alert.tsx'

interface ToastItem {
  id: number
  title: string
  description?: string
  variant: AlertVariant
}

interface ToastApi {
  push: (toast: Omit<ToastItem, 'id'>) => void
}

const ToastContext = createContext<ToastApi | null>(null)

export function useToast() {
  const api = useContext(ToastContext)
  if (!api) throw new Error('useToast precisa estar dentro de ToastProvider')
  return api
}

export function ToastProvider({ children }: { children: ReactNode }) {
  const [items, setItems] = useState<ToastItem[]>([])
  const api = useMemo<ToastApi>(
    () => ({
      push: (toast) => {
        const id = Date.now()
        setItems((current) => [...current, { ...toast, id }])
        window.setTimeout(() => {
          setItems((current) => current.filter((item) => item.id !== id))
        }, 4000)
      },
    }),
    [],
  )

  return (
    <ToastContext.Provider value={api}>
      {children}
      <div
        aria-live="polite"
        className="fixed right-4 bottom-4 z-[var(--brasea-z-toast)] flex w-[min(22rem,calc(100vw-2rem))] flex-col gap-2"
      >
        {items.map((item) => (
          <Alert key={item.id} variant={item.variant} title={item.title}>
            {item.description}
          </Alert>
        ))}
      </div>
    </ToastContext.Provider>
  )
}
