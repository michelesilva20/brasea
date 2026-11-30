/**
 * Avisos de exemplo para a central da pré-visualização.
 * Não são eventos da operação e não são gravados.
 */

export interface PreviewNotification {
  id: string
  title: string
  body: string
  timeLabel: string
  tone: 'stock' | 'order' | 'info'
  unread: boolean
  path?: string
}

export const previewNotifications: PreviewNotification[] = [
  {
    id: 'fixture-stock',
    title: 'Exemplo: estoque de muçarela',
    body: 'Aviso demonstrativo para validar a lista. Não é um evento real.',
    timeLabel: 'há 2 h',
    tone: 'stock',
    unread: true,
    path: '/preview/management/inventory',
  },
  {
    id: 'fixture-orders',
    title: 'Exemplo: pedidos em preparo',
    body: 'Aviso demonstrativo. Nenhum pedido foi consultado.',
    timeLabel: 'há 5 h',
    tone: 'order',
    unread: true,
    path: '/preview/management/orders',
  },
  {
    id: 'fixture-preview',
    title: 'Pré-visualização',
    body: 'Marcar como lida altera só esta tela e se perde ao atualizar.',
    timeLabel: 'hoje',
    tone: 'info',
    unread: false,
  },
]
