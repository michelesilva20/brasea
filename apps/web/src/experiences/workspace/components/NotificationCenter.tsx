import { useState } from 'react'
import { useNavigate } from 'react-router'
import { Bell, Info, Package, Receipt } from 'lucide-react'
import { Drawer, IconButton } from '@brasea/ui'
import { useMediaQuery } from '../../../shared/hooks/useMediaQuery.ts'
import { previewNotifications, type PreviewNotification } from '../notifications.ts'
import { AnchoredPanel } from './AnchoredPanel.tsx'

const tones = {
  stock: Package,
  order: Receipt,
  info: Info,
} as const

function NotificationList({
  items,
  onRead,
  onOpen,
}: {
  items: PreviewNotification[]
  onRead: (id: string) => void
  onOpen: (item: PreviewNotification) => void
}) {
  if (items.length === 0) {
    return (
      <p role="status" className="m-0 text-sm text-fg-muted">
        Nenhum aviso demonstrativo.
      </p>
    )
  }
  return (
    <div className="flex flex-col gap-3">
      <p className="m-0 text-xs text-fg-muted">
        Exemplos locais. Marcar como lida vale só nesta pré-visualização, até a página ser
        atualizada.
      </p>
      <ul className="m-0 flex list-none flex-col gap-2 p-0">
        {items.map((item) => {
          const Icon = tones[item.tone]
          return (
            <li key={item.id} className="rounded-cards border border-line/80 px-3 py-2.5">
              <div className="flex items-start gap-3">
                <span aria-hidden="true" className="mt-0.5 text-primary">
                  <Icon size={18} strokeWidth={1.75} />
                </span>
                <div className="min-w-0 flex-1">
                  <p className="m-0 text-sm font-semibold">{item.title}</p>
                  <p className="m-0 mt-1 text-xs leading-snug text-fg-muted">{item.body}</p>
                  <p className="m-0 mt-1 text-[0.6875rem] text-fg-muted">
                    <span className="sr-only">{item.unread ? 'Não lido. ' : 'Lido. '}</span>
                    {item.timeLabel}
                  </p>
                </div>
              </div>
              <div className="mt-2 flex flex-wrap gap-2">
                {item.unread ? (
                  <button
                    type="button"
                    className="brasea-halo-focus rounded-full px-2 py-1 text-xs font-medium text-fg"
                    onClick={() => onRead(item.id)}
                  >
                    Marcar como lida
                  </button>
                ) : null}
                {item.path ? (
                  <button
                    type="button"
                    className="brasea-halo-focus rounded-full px-2 py-1 text-xs font-semibold text-primary"
                    onClick={() => onOpen(item)}
                  >
                    Abrir aviso
                  </button>
                ) : null}
              </div>
            </li>
          )
        })}
      </ul>
    </div>
  )
}

/** Central demonstrativa. No telefone abre gaveta; no desktop, painel ancorado. */
export function NotificationCenter() {
  const navigate = useNavigate()
  const compact = useMediaQuery('(max-width: 767px)')
  const [open, setOpen] = useState(false)
  const [items, setItems] = useState(previewNotifications)
  const unread = items.some((item) => item.unread)

  const markRead = (id: string) => {
    setItems((current) =>
      current.map((item) => (item.id === id ? { ...item, unread: false } : item)),
    )
  }

  const openItem = (item: PreviewNotification) => {
    if (!item.path) return
    setOpen(false)
    navigate(item.path)
  }

  const trigger = (
    <IconButton
      label={unread ? 'Avisos demonstrativos, há não lidos' : 'Avisos demonstrativos'}
      variant="subtle"
      aria-expanded={open}
      aria-haspopup="dialog"
      icon={
        <span className="relative inline-flex">
          <Bell size={20} strokeWidth={1.75} />
          {unread ? (
            <span
              aria-hidden="true"
              className="absolute -top-0.5 -right-0.5 size-2 rounded-full bg-primary ring-2 ring-surface"
            />
          ) : null}
        </span>
      }
      onClick={() => setOpen((value) => !value)}
    />
  )

  const list = <NotificationList items={items} onRead={markRead} onOpen={openItem} />

  if (compact) {
    return (
      <>
        {trigger}
        <Drawer open={open} onClose={() => setOpen(false)} title="Avisos demonstrativos">
          {list}
        </Drawer>
      </>
    )
  }

  return (
    <AnchoredPanel
      label="Avisos demonstrativos"
      open={open}
      onClose={() => setOpen(false)}
      trigger={trigger}
    >
      {list}
    </AnchoredPanel>
  )
}
