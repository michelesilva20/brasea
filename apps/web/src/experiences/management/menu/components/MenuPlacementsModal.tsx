import { Button, Modal, Skeleton } from '@brasea/ui'
import { useBusiness } from '../../../organization/BusinessProvider.tsx'
import { useRemote } from '../../useCatalog.ts'
import { listMenuPlacements, menuFailureMessage } from '../menu-api.ts'
import { AvailabilityBadge, Price, PriceSourceBadge } from './MenuParts.tsx'

/**
 * Unidades em que o produto está no cardápio (somente leitura). O OWNER vê a organização
 * inteira; papéis com escopo de unidade consultam só a própria unidade.
 */
export function MenuPlacementsModal({
  productId,
  productName,
  onClose,
}: {
  productId: string
  productName: string
  onClose: () => void
}) {
  const business = useBusiness()
  const access = business.access
  const organizationId = business.organizationId
  const unitScoped = access.status === 'ready' && access.scope === 'UNIT'
  const unitId = unitScoped
    ? business.unitId && access.unitIds.includes(business.unitId)
      ? business.unitId
      : (access.unitIds[0] ?? null)
    : null
  const key =
    organizationId && access.status === 'ready' && (!unitScoped || unitId)
      ? [`${organizationId}:${unitId ?? '-'}`, 'menu-placements', productId].join('|')
      : null
  const placements = useRemote(key, (signal) =>
    listMenuPlacements(organizationId!, productId, unitId, signal),
  )
  const units = business.units.status === 'ready' ? business.units.items : []
  const unitName = (id: string) => units.find((unit) => unit.id === id)?.displayName ?? 'Unidade'
  const state = placements.state

  return (
    <Modal
      open
      onClose={onClose}
      size="md"
      title={`Cardápios com ${productName}`}
      description="Unidades em que o produto está no cardápio, com o preço efetivo e a disponibilidade."
      footer={
        <Button variant="ghost" onClick={onClose}>
          Fechar
        </Button>
      }
    >
      {state.status === 'failed' ? (
        <p className="m-0 text-sm text-danger" role="alert">
          {menuFailureMessage(state.failure)}
        </p>
      ) : state.status !== 'ready' ? (
        <div aria-label="Carregando cardápios" className="grid gap-2">
          <Skeleton className="h-10 w-full" />
        </div>
      ) : state.data.items.length === 0 ? (
        <p className="m-0 text-sm text-fg-muted">
          {unitScoped
            ? 'O produto não está no cardápio da sua unidade.'
            : 'O produto ainda não está no cardápio de nenhuma unidade.'}
        </p>
      ) : (
        <ul aria-label="Unidades com o produto" className="m-0 grid list-none gap-2 p-0">
          {state.data.items.map((placement) => (
            <li
              key={placement.itemId}
              className="flex flex-wrap items-center justify-between gap-2 rounded-panels border border-line p-3"
            >
              <span className="font-medium">{unitName(placement.unitId)}</span>
              <span className="flex flex-wrap items-center gap-2 text-sm">
                <Price money={placement.effectivePrice} />
                <PriceSourceBadge source={placement.priceSource} />
                <AvailabilityBadge availability={placement.availability} reason={null} />
              </span>
            </li>
          ))}
        </ul>
      )}
    </Modal>
  )
}
