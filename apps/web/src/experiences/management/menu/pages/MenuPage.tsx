import { useEffect, useMemo, useState, type DragEvent } from 'react'
import {
  ArrowDown,
  ArrowUp,
  CirclePause,
  FileWarning,
  GripVertical,
  ListOrdered,
  PackagePlus,
  Plus,
  Tag,
  UtensilsCrossed,
  X,
} from 'lucide-react'
import {
  Alert,
  Badge,
  Breadcrumb,
  Button,
  ConfirmDialog,
  EmptyState,
  FilterBar,
  IconButton,
  MetricCard,
  MotionReveal,
  PageContainer,
  PageHeader,
  SearchInput,
  Select,
  Skeleton,
  useToast,
} from '@brasea/ui'
import type { ManagementFailure } from '../../api.ts'
import { ManagementSections } from '../../components/ManagementNav.tsx'
import { formatDecimal } from '../../inventory/decimal.ts'
import { newIdempotencyKey, scopeKey, useRemote } from '../../useCatalog.ts'
import {
  listMenuItemCosts,
  menuFailureMessage,
  move,
  orderOf,
  readMenu,
  readMenuSummary,
  removeMenuItem,
  reorderMenu,
  resumeMenuItem,
  type AvailabilityFilter,
  type MenuItem,
  type MenuItemCost,
  type MenuSection,
} from '../menu-api.ts'
import { useMenuScope } from '../useMenuScope.ts'
import {
  AvailabilityBadge,
  MenuError,
  MenuItemCostSummary,
  MenuUnitRequired,
  Price,
  PriceSourceBadge,
} from '../components/MenuParts.tsx'
import { AddMenuItemsModal, MenuPauseModal, MenuPriceModal } from '../components/MenuItemModals.tsx'

type Dialog =
  | { kind: 'add' }
  | { kind: 'price'; item: MenuItem }
  | { kind: 'pause'; item: MenuItem }
  | { kind: 'remove'; item: MenuItem; key: string }

type Dragging =
  { kind: 'section'; index: number } | { kind: 'item'; section: number; index: number }

/**
 * Cardápio da unidade (ENG-019). Seções seguem as categorias do catálogo, na ordem da
 * unidade; cada item mostra o preço efetivo (da unidade ou do catálogo), a disponibilidade e
 * se tem ficha técnica. Tudo vem da API real; o servidor decide cada chamada.
 */
export function MenuPage() {
  const { scope, missingUnit, unitName, canManage, canPause, canReadCosts } = useMenuScope()
  const toast = useToast()
  const [searchInput, setSearchInput] = useState('')
  const [search, setSearch] = useState('')
  const [sectionId, setSectionId] = useState('')
  const [availability, setAvailability] = useState<AvailabilityFilter>('ALL')
  const [version, setVersion] = useState(0)
  const [dialog, setDialog] = useState<Dialog | null>(null)
  const [busy, setBusy] = useState<string | null>(null)
  const [draft, setDraft] = useState<MenuSection[] | null>(null)
  const [dragging, setDragging] = useState<Dragging | null>(null)
  const [orderFailure, setOrderFailure] = useState<ManagementFailure | null>(null)
  const [savingOrder, setSavingOrder] = useState(false)
  const [removing, setRemoving] = useState(false)

  useEffect(() => {
    const timer = window.setTimeout(() => setSearch(searchInput.trim()), 300)
    return () => window.clearTimeout(timer)
  }, [searchInput])

  const filtered = Boolean(search || sectionId || availability !== 'ALL')
  const query = useMemo(
    () => ({ search, sectionId, availability }),
    [search, sectionId, availability],
  )
  const full = useRemote(scopeKey(scope, 'menu', version), (signal) =>
    readMenu(scope!, null, signal),
  )
  const view = useRemote(
    filtered ? scopeKey(scope, 'menu-filtered', JSON.stringify(query), version) : null,
    (signal) => readMenu(scope!, query, signal),
  )
  const summary = useRemote(scopeKey(scope, 'menu-summary', version), (signal) =>
    readMenuSummary(scope!, signal),
  )
  const costs = useRemote(
    canReadCosts ? scopeKey(scope, 'menu-item-costs', version) : null,
    (signal) => listMenuItemCosts(scope!, signal),
  )

  const fullMenu = full.state.status === 'ready' ? full.state.data : null
  const source = filtered ? view : full
  const state = source.state
  const sections: MenuSection[] | null =
    draft ??
    (state.status === 'ready'
      ? state.data.sections
      : state.status === 'loading'
        ? (state.previous?.sections ?? null)
        : null)
  const costByItem = useMemo(() => {
    const map = new Map<string, MenuItemCost>()
    if (costs.state.status === 'ready') {
      for (const cost of costs.state.data.items) map.set(cost.menuItemId, cost)
    }
    return map
  }, [costs.state])
  const totals = summary.state.status === 'ready' ? summary.state.data : null
  const metric = (value: number | undefined) => ({
    value: totals && value !== undefined ? formatDecimal(String(value)) : undefined,
    loading: !totals && summary.state.status !== 'failed',
    error: summary.state.status === 'failed' ? 'Indisponível' : undefined,
  })
  const itemCount = sections?.reduce((total, section) => total + section.items.length, 0) ?? 0

  function refresh() {
    setVersion((value) => value + 1)
  }

  function clearFilters() {
    setSearchInput('')
    setSearch('')
    setSectionId('')
    setAvailability('ALL')
  }

  async function resume(item: MenuItem) {
    if (!scope || busy) return
    setBusy(item.id)
    const result = await resumeMenuItem(scope, item.id, newIdempotencyKey())
    setBusy(null)
    if (!result.ok) {
      toast.push({
        variant: 'error',
        title: 'O item não foi retomado',
        description: menuFailureMessage(result.failure),
      })
      return
    }
    toast.push({ variant: 'success', title: `${item.productName} voltou a ficar disponível` })
    refresh()
  }

  async function confirmRemove() {
    if (!scope || dialog?.kind !== 'remove' || removing) return
    setRemoving(true)
    const result = await removeMenuItem(scope, dialog.item.id, dialog.key)
    setRemoving(false)
    if (!result.ok) {
      toast.push({
        variant: 'error',
        title: 'O item não foi retirado',
        description: menuFailureMessage(result.failure),
      })
      return
    }
    toast.push({ variant: 'success', title: `${dialog.item.productName} saiu do cardápio` })
    setDialog(null)
    refresh()
  }

  function startArranging() {
    if (!fullMenu) return
    clearFilters()
    setOrderFailure(null)
    setDraft(fullMenu.sections)
  }

  function moveSection(from: number, to: number) {
    setDraft((current) => (current ? move(current, from, to) : current))
  }

  function moveItem(section: number, from: number, to: number) {
    setDraft((current) =>
      current
        ? current.map((entry, index) =>
            index === section ? { ...entry, items: move(entry.items, from, to) } : entry,
          )
        : current,
    )
  }

  async function saveOrder() {
    if (!scope || !draft || !fullMenu || savingOrder) return
    setSavingOrder(true)
    setOrderFailure(null)
    const result = await reorderMenu(scope, fullMenu.version, orderOf({ sections: draft }))
    setSavingOrder(false)
    if (!result.ok) {
      setOrderFailure(result.failure)
      return
    }
    setDraft(null)
    toast.push({ variant: 'success', title: 'Ordem do cardápio salva' })
    refresh()
  }

  function dropOn(target: Dragging, event: DragEvent) {
    event.preventDefault()
    if (!dragging || dragging.kind !== target.kind) return
    if (dragging.kind === 'section' && target.kind === 'section') {
      moveSection(dragging.index, target.index)
    } else if (
      dragging.kind === 'item' &&
      target.kind === 'item' &&
      dragging.section === target.section
    ) {
      moveItem(target.section, dragging.index, target.index)
    }
    setDragging(null)
  }

  const arranging = draft !== null

  return (
    <main className="px-4 pt-6 pb-16 sm:px-8">
      <PageContainer>
        <Breadcrumb
          items={[
            { label: 'Workspace' },
            { label: 'Management' },
            { label: 'Cardápio', current: true },
          ]}
        />
        <PageHeader
          eyebrow={`Management · Cardápio${unitName ? ` · ${unitName}` : ''}`}
          title="Cardápio da unidade"
          description="O que esta unidade oferece, em que ordem e por qual preço. O catálogo continua sendo a fonte dos produtos; aqui só se escolhe o que entra, o preço local e o que está pausado."
          actions={
            canManage && scope && !missingUnit ? (
              <div className="flex flex-wrap items-center gap-3">
                {arranging ? null : (
                  <Button
                    variant="outline"
                    leftIcon={<ListOrdered aria-hidden="true" size={18} />}
                    onClick={startArranging}
                    disabled={!fullMenu || fullMenu.sections.length === 0}
                  >
                    Organizar ordem
                  </Button>
                )}
                <Button
                  leftIcon={<Plus aria-hidden="true" size={18} />}
                  onClick={() => setDialog({ kind: 'add' })}
                  disabled={arranging}
                >
                  Incluir produtos
                </Button>
              </div>
            ) : undefined
          }
        />
        <ManagementSections />
        {!canManage && canPause ? (
          <p className="m-0 text-sm text-fg-muted" role="note">
            Seu vínculo pausa e retoma itens nesta unidade. Incluir, retirar, mudar preço e
            organizar a ordem exigem menu.manage.
          </p>
        ) : !canManage && !canPause ? (
          <p className="m-0 text-sm text-fg-muted" role="note">
            Consulta somente leitura.
          </p>
        ) : null}
        {missingUnit ? (
          <section className="brasea-card p-5">
            <MenuUnitRequired />
          </section>
        ) : (
          <>
            <section
              aria-label="Indicadores do cardápio"
              className="grid gap-4 sm:grid-cols-2 xl:grid-cols-5"
            >
              <MetricCard
                icon={<UtensilsCrossed size={18} />}
                label="Itens no cardápio"
                {...metric(totals?.items)}
              />
              <MetricCard
                icon={<CirclePause size={18} />}
                label="Pausados"
                {...metric(totals?.paused)}
              />
              <MetricCard
                icon={<Tag size={18} />}
                label="Com preço da unidade"
                {...metric(totals?.withUnitPrice)}
              />
              <MetricCard
                icon={<PackagePlus size={18} />}
                label="Ativos fora do cardápio"
                {...metric(totals?.activeProductsOffMenu)}
              />
              <MetricCard
                icon={<FileWarning size={18} />}
                label="Sem ficha técnica"
                {...metric(totals?.withoutRecipe)}
              />
            </section>
            {arranging ? (
              <Alert variant="info" title="Organizando a ordem">
                <span className="flex flex-wrap items-center gap-3">
                  Arraste seções e itens, ou use os botões de subir e descer. Nada muda até salvar.
                  <Button onClick={() => void saveOrder()} loading={savingOrder}>
                    Salvar ordem
                  </Button>
                  <Button
                    variant="ghost"
                    onClick={() => {
                      setDraft(null)
                      setOrderFailure(null)
                    }}
                    disabled={savingOrder}
                  >
                    Cancelar
                  </Button>
                </span>
              </Alert>
            ) : (
              <FilterBar label="Filtros do cardápio">
                <div className="grid w-full gap-3 sm:grid-cols-2 xl:grid-cols-[minmax(14rem,1.6fr)_repeat(2,minmax(9rem,1fr))_auto]">
                  <SearchInput
                    label="Buscar por produto ou SKU"
                    value={searchInput}
                    maxLength={100}
                    onChange={(event) => setSearchInput(event.target.value)}
                  />
                  <Select
                    label="Seção"
                    value={sectionId}
                    onChange={(event) => setSectionId(event.target.value)}
                  >
                    <option value="">Todas as seções</option>
                    {(fullMenu?.sections ?? []).map((section) => (
                      <option key={section.categoryId} value={section.categoryId}>
                        {section.name}
                      </option>
                    ))}
                  </Select>
                  <Select
                    label="Disponibilidade"
                    value={availability}
                    onChange={(event) => setAvailability(event.target.value as AvailabilityFilter)}
                  >
                    <option value="ALL">Disponíveis e pausados</option>
                    <option value="AVAILABLE">Disponíveis</option>
                    <option value="PAUSED">Pausados</option>
                  </Select>
                  {filtered || searchInput ? (
                    <Button
                      variant="ghost"
                      className="self-end"
                      leftIcon={<X aria-hidden="true" size={16} />}
                      onClick={clearFilters}
                    >
                      Limpar filtros
                    </Button>
                  ) : null}
                </div>
              </FilterBar>
            )}
            {orderFailure ? (
              <Alert variant="error" title="A ordem não foi salva">
                {menuFailureMessage(orderFailure)}
              </Alert>
            ) : null}
            <section
              aria-label="Itens do cardápio"
              aria-busy={state.status === 'loading'}
              className="grid gap-4"
            >
              {state.status === 'failed' && !arranging ? (
                <div className="brasea-card p-5">
                  <MenuError failure={state.failure} onRetry={source.reload} />
                </div>
              ) : sections === null ? (
                <div aria-label="Carregando cardápio" className="brasea-card grid gap-3 p-5">
                  <Skeleton className="h-10 w-full" />
                  <Skeleton className="h-10 w-full" />
                  <Skeleton className="h-10 w-full" />
                </div>
              ) : itemCount === 0 ? (
                <div className="brasea-card p-5">
                  <EmptyState
                    title={
                      filtered
                        ? 'Nenhum item corresponde aos filtros'
                        : 'O cardápio desta unidade está vazio'
                    }
                    description={
                      filtered
                        ? 'Ajuste a busca ou limpe os filtros.'
                        : canManage
                          ? 'Inclua produtos ativos do catálogo para montar o cardápio.'
                          : 'Quem administra o cardápio ainda não incluiu produtos nesta unidade.'
                    }
                    action={
                      filtered ? (
                        <Button variant="outline" onClick={clearFilters}>
                          Limpar filtros
                        </Button>
                      ) : canManage ? (
                        <Button onClick={() => setDialog({ kind: 'add' })}>Incluir produtos</Button>
                      ) : undefined
                    }
                  />
                </div>
              ) : (
                <MotionReveal key={arranging ? 'arranging' : 'menu'} className="grid gap-4">
                  {sections.map((section, sectionIndex) => (
                    <section
                      key={section.categoryId}
                      aria-labelledby={`menu-section-${section.categoryId}`}
                      className="brasea-card p-3 sm:p-5"
                      draggable={arranging}
                      onDragStart={(event) => {
                        if (event.target !== event.currentTarget) return
                        setDragging({ kind: 'section', index: sectionIndex })
                      }}
                      onDragOver={(event) => {
                        if (dragging?.kind === 'section') event.preventDefault()
                      }}
                      onDrop={(event) => dropOn({ kind: 'section', index: sectionIndex }, event)}
                    >
                      <header className="mb-3 flex flex-wrap items-center justify-between gap-2">
                        <h2
                          id={`menu-section-${section.categoryId}`}
                          className="m-0 flex items-center gap-2 text-lg font-semibold"
                        >
                          {arranging ? (
                            <GripVertical aria-hidden="true" size={18} className="text-fg-muted" />
                          ) : null}
                          {section.name}
                          <span className="text-sm font-normal text-fg-muted">
                            {section.items.length} {section.items.length === 1 ? 'item' : 'itens'}
                          </span>
                        </h2>
                        {arranging ? (
                          <span className="flex gap-1">
                            <IconButton
                              label={`Mover seção ${section.name} para cima`}
                              icon={<ArrowUp size={16} />}
                              disabled={sectionIndex === 0}
                              onClick={() => moveSection(sectionIndex, sectionIndex - 1)}
                            />
                            <IconButton
                              label={`Mover seção ${section.name} para baixo`}
                              icon={<ArrowDown size={16} />}
                              disabled={sectionIndex === sections.length - 1}
                              onClick={() => moveSection(sectionIndex, sectionIndex + 1)}
                            />
                          </span>
                        ) : null}
                      </header>
                      <ul
                        aria-label={`Itens de ${section.name}`}
                        className="m-0 grid list-none gap-2 p-0"
                      >
                        {section.items.map((item, itemIndex) => (
                          <li
                            key={item.id}
                            aria-label={item.productName}
                            draggable={arranging}
                            onDragStart={(event) => {
                              event.stopPropagation()
                              setDragging({ kind: 'item', section: sectionIndex, index: itemIndex })
                            }}
                            onDragOver={(event) => {
                              if (dragging?.kind === 'item' && dragging.section === sectionIndex) {
                                event.preventDefault()
                                event.stopPropagation()
                              }
                            }}
                            onDrop={(event) => {
                              event.stopPropagation()
                              dropOn(
                                { kind: 'item', section: sectionIndex, index: itemIndex },
                                event,
                              )
                            }}
                            className="grid gap-3 rounded-panels border border-line p-3 md:grid-cols-[minmax(12rem,2fr)_minmax(9rem,1fr)_minmax(8rem,1fr)_auto] md:items-center"
                          >
                            <div className="flex min-w-0 items-start gap-2">
                              {arranging ? (
                                <GripVertical
                                  aria-hidden="true"
                                  size={18}
                                  className="mt-1 shrink-0 cursor-grab text-fg-muted"
                                />
                              ) : null}
                              <div className="min-w-0">
                                <p className="m-0 font-medium">{item.productName}</p>
                                <p className="m-0 flex flex-wrap items-center gap-2 text-xs text-fg-muted">
                                  {item.productSku}
                                  {item.hasRecipe ? null : (
                                    <Badge tone="warning">sem ficha técnica</Badge>
                                  )}
                                </p>
                              </div>
                            </div>
                            <div className="grid gap-1">
                              <span className="font-semibold">
                                <Price money={item.effectivePrice} />
                              </span>
                              <span>
                                <PriceSourceBadge source={item.priceSource} />
                              </span>
                            </div>
                            <div className="grid gap-1">
                              <span>
                                <AvailabilityBadge
                                  availability={item.availability}
                                  reason={item.pauseReason}
                                />
                              </span>
                              {canReadCosts ? (
                                <MenuItemCostSummary cost={costByItem.get(item.id)} />
                              ) : null}
                            </div>
                            <div className="flex flex-wrap gap-2 md:justify-end">
                              {arranging ? (
                                <>
                                  <IconButton
                                    label={`Mover ${item.productName} para cima`}
                                    icon={<ArrowUp size={16} />}
                                    disabled={itemIndex === 0}
                                    onClick={() => moveItem(sectionIndex, itemIndex, itemIndex - 1)}
                                  />
                                  <IconButton
                                    label={`Mover ${item.productName} para baixo`}
                                    icon={<ArrowDown size={16} />}
                                    disabled={itemIndex === section.items.length - 1}
                                    onClick={() => moveItem(sectionIndex, itemIndex, itemIndex + 1)}
                                  />
                                </>
                              ) : (
                                <>
                                  {canPause ? (
                                    item.availability === 'AVAILABLE' ? (
                                      <Button
                                        variant="secondary"
                                        aria-label={`Pausar ${item.productName}`}
                                        onClick={() => setDialog({ kind: 'pause', item })}
                                      >
                                        Pausar
                                      </Button>
                                    ) : (
                                      <Button
                                        variant="secondary"
                                        aria-label={`Retomar ${item.productName}`}
                                        loading={busy === item.id}
                                        disabled={busy !== null}
                                        onClick={() => void resume(item)}
                                      >
                                        Retomar
                                      </Button>
                                    )
                                  ) : null}
                                  {canManage ? (
                                    <>
                                      <Button
                                        variant="outline"
                                        aria-label={`Alterar preço de ${item.productName}`}
                                        onClick={() => setDialog({ kind: 'price', item })}
                                      >
                                        Preço
                                      </Button>
                                      <Button
                                        variant="ghost"
                                        aria-label={`Retirar ${item.productName} do cardápio`}
                                        onClick={() =>
                                          setDialog({
                                            kind: 'remove',
                                            item,
                                            key: newIdempotencyKey(),
                                          })
                                        }
                                      >
                                        Retirar
                                      </Button>
                                    </>
                                  ) : null}
                                </>
                              )}
                            </div>
                          </li>
                        ))}
                      </ul>
                    </section>
                  ))}
                </MotionReveal>
              )}
            </section>
          </>
        )}
      </PageContainer>
      {scope && dialog?.kind === 'add' ? (
        <AddMenuItemsModal
          scope={scope}
          onClose={() => setDialog(null)}
          onSaved={(items) => {
            setDialog(null)
            toast.push({
              variant: 'success',
              title:
                items.length === 1
                  ? '1 produto incluído no cardápio'
                  : `${items.length} produtos incluídos no cardápio`,
            })
            refresh()
          }}
        />
      ) : null}
      {scope && dialog?.kind === 'price' ? (
        <MenuPriceModal
          scope={scope}
          item={dialog.item}
          onClose={() => setDialog(null)}
          onSaved={(item) => {
            setDialog(null)
            toast.push({
              variant: 'success',
              title:
                item.priceSource === 'UNIT'
                  ? `Preço da unidade salvo para ${item.productName}`
                  : `${item.productName} voltou ao preço do catálogo`,
            })
            refresh()
          }}
        />
      ) : null}
      {scope && dialog?.kind === 'pause' ? (
        <MenuPauseModal
          scope={scope}
          item={dialog.item}
          onClose={() => setDialog(null)}
          onSaved={(item) => {
            setDialog(null)
            toast.push({ variant: 'success', title: `${item.productName} foi pausado` })
            refresh()
          }}
        />
      ) : null}
      <ConfirmDialog
        open={dialog?.kind === 'remove'}
        title={dialog?.kind === 'remove' ? `Retirar ${dialog.item.productName}?` : 'Retirar item?'}
        description="O produto sai do cardápio desta unidade e o preço da unidade é descartado. O catálogo e as fichas técnicas não mudam; você pode incluí-lo de novo depois."
        confirmLabel="Retirar"
        destructive
        loading={removing}
        onConfirm={() => void confirmRemove()}
        onClose={() => setDialog(null)}
      />
    </main>
  )
}
