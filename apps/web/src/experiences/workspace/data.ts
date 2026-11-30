import { previewOrganization } from '../../shared/context/organization.ts'

/**
 * DADOS DE EXEMPLO — somente para a pré-visualização do layout da plataforma.
 *
 * Nada aqui vem de API, banco ou serviço: são valores estáticos usados para demonstrar a
 * composição visual. Não representam operação real, não devem ser tratados como contrato e serão
 * substituídos quando as missões de negócio forem autorizadas.
 */

export type ChartMetric = 'faturamento' | 'pedidos' | 'ticket'

export interface ChartSeries {
  label: string
  /** Valor a exibir no destaque (último ponto). */
  format: (value: number) => string
  values: number[]
  /** Valores do período anterior (linha de comparação). */
  previous: number[]
}

export const WEEK_DAYS = ['Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb', 'Dom'] as const

const brl = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })
const integer = new Intl.NumberFormat('pt-BR')

export const formatBrl = (value: number) => brl.format(value)
export const formatInteger = (value: number) => integer.format(value)

export const chartSeries: Record<ChartMetric, ChartSeries> = {
  faturamento: {
    label: 'Faturamento',
    format: formatBrl,
    values: [14200, 16800, 15100, 19400, 18300, 22700, 24580],
    previous: [12100, 13900, 14400, 15200, 16100, 17800, 21900],
  },
  pedidos: {
    label: 'Pedidos',
    format: (v) => `${formatInteger(v)} pedidos`,
    values: [74, 88, 81, 102, 97, 119, 128],
    previous: [66, 74, 79, 84, 90, 98, 114],
  },
  ticket: {
    label: 'Ticket médio',
    format: formatBrl,
    values: [61.4, 63.2, 62.5, 64.9, 66.1, 66.8, 67.9],
    previous: [58.2, 59.9, 60.4, 61.3, 62.2, 63.7, 65.8],
  },
}

export const unit = {
  name: previewOrganization.organization?.name ?? 'Forno 27',
  place: previewOrganization.unit?.name ?? 'Unidade Centro',
} as const
export const user = { name: 'Helena Lima', initials: 'HL' } as const

export interface Kpi {
  id: string
  label: string
  value: string
  delta: string
  /** `down` com variação positiva para o negócio ainda é bom (ex.: tempo de preparo). */
  trend: 'up' | 'down'
  spark: number[]
}

export const kpis: Kpi[] = [
  {
    id: 'faturamento',
    label: 'Faturamento',
    value: 'R$ 24.580',
    delta: '+12,8%',
    trend: 'up',
    spark: [12, 15, 13, 17, 16, 21, 24],
  },
  {
    id: 'pedidos',
    label: 'Pedidos',
    value: '128',
    delta: '+9,4%',
    trend: 'up',
    spark: [8, 9, 8, 11, 10, 12, 13],
  },
  {
    id: 'ticket',
    label: 'Ticket médio',
    value: 'R$ 67,90',
    delta: '+3,1%',
    trend: 'up',
    spark: [6, 6.3, 6.2, 6.5, 6.6, 6.7, 6.8],
  },
  {
    id: 'preparo',
    label: 'Tempo de preparo',
    value: '14 min',
    delta: '−8,1%',
    trend: 'down',
    spark: [18, 17, 17, 16, 15, 15, 14],
  },
]

export const insights = [
  {
    id: 'combos',
    title: 'Combos em alta',
    text: 'Os combos cresceram 18,4% nesta semana. Considere ampliá-los no cardápio.',
    icon: 'trend',
  },
  {
    id: 'estoque',
    title: 'Muçarela em 2 dias',
    text: 'Estoque abaixo do mínimo definido para o fim de semana.',
    icon: 'stock',
  },
  {
    id: 'demanda',
    title: 'Sábado com alta prevista',
    text: '+22% de pedidos esperados no próximo sábado.',
    icon: 'calendar',
  },
] as const

export const orders = [
  { id: '#0128', items: '2× Margherita', status: 'preparo', time: '4 min' },
  { id: '#0127', items: '1× Pepperoni, 1× Calabresa', status: 'preparo', time: '7 min' },
  { id: '#0126', items: '1× Margherita', status: 'pronto', time: 'Aguardando retirada' },
  { id: '#0125', items: '3× Quatro Queijos', status: 'entrega', time: 'Há 6 min' },
] as const

export const criticalStock = [
  { name: 'Muçarela', amount: '3,8 kg', level: 38 },
  { name: 'Molho de tomate', amount: '7,6 kg', level: 76 },
  { name: 'Farinha italiana', amount: '29 kg', level: 90 },
] as const

export const topProducts = [
  { name: 'Pizza Margherita', orders: 142, revenue: 'R$ 12.826', share: 32 },
  { name: 'Pizza Pepperoni', orders: 118, revenue: 'R$ 12.053', share: 21 },
  { name: 'Calabresa artesanal', orders: 96, revenue: 'R$ 9.640', share: 14 },
] as const
