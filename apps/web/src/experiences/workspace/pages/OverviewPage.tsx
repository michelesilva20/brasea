import { BloomPanel } from '../components/BloomPanel.tsx'
import { Hero } from '../components/Hero.tsx'
import { KpiCards } from '../components/KpiCards.tsx'
import { CriticalStock, OrdersInProgress, TopProducts } from '../components/OperationLists.tsx'
import { SalesChart } from '../components/SalesChart.tsx'

/**
 * Visão geral (pré-visualização do layout). Composição: saudação editorial, indicadores,
 * desempenho + Bloom, e listas operacionais. Todos os valores são dados de exemplo.
 */
export function OverviewPage() {
  return (
    <div className="flex flex-col gap-5">
      <Hero />
      <KpiCards />
      <div className="grid gap-5 xl:grid-cols-[minmax(0,1.7fr)_minmax(0,1fr)]">
        <SalesChart />
        <BloomPanel />
      </div>
      <div className="grid gap-5 lg:grid-cols-2 2xl:grid-cols-3">
        <OrdersInProgress />
        <CriticalStock />
        <div className="lg:col-span-2 2xl:col-span-1 [&>section]:h-full">
          <TopProducts />
        </div>
      </div>
    </div>
  )
}
