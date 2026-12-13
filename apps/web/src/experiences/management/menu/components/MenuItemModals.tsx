import { useEffect, useRef, useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Alert, Badge, Button, Checkbox, Input, Modal, SearchInput, Skeleton } from '@brasea/ui'
import type { ManagementFailure } from '../../api.ts'
import { parsePrice, toInput } from '../../money.ts'
import { newIdempotencyKey, scopeKey, useRemote } from '../../useCatalog.ts'
import {
  addMenuItems,
  changeMenuItemPrice,
  listMenuCandidates,
  menuFailureMessage,
  pauseMenuItem,
  type MenuItem,
  type MenuScope,
} from '../menu-api.ts'
import { Price } from './MenuParts.tsx'

const MAX_SELECTION = 50

export const parseUnitPrice = (raw: string) =>
  parsePrice(raw, { subject: 'O preço da unidade', missing: 'Informe o preço da unidade.' })

const priceSchema = z.object({ price: z.string() }).superRefine((values, context) => {
  const price = parseUnitPrice(values.price)
  if (!price.ok) context.addIssue({ code: 'custom', path: ['price'], message: price.message })
})

/**
 * Preço da unidade (menu.manage). Sem preço próprio o item usa o preço do catálogo; o
 * valor digitado em pt-BR vira texto decimal sem passar por número.
 */
export function MenuPriceModal({
  scope,
  item,
  onClose,
  onSaved,
}: {
  scope: MenuScope
  item: MenuItem
  onClose: () => void
  onSaved: (item: MenuItem) => void
}) {
  const [failure, setFailure] = useState<ManagementFailure | null>(null)
  const [saving, setSaving] = useState(false)
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<{ price: string }>({
    resolver: zodResolver(priceSchema),
    defaultValues: { price: item.unitPrice ? toInput(item.unitPrice.amount) : '' },
  })

  async function save(amount: string | null) {
    if (saving) return
    setSaving(true)
    setFailure(null)
    const result = await changeMenuItemPrice(scope, item, amount)
    setSaving(false)
    if (!result.ok) {
      setFailure(result.failure)
      return
    }
    onSaved(result.body)
  }

  return (
    <Modal
      open
      onClose={onClose}
      dismissible={!saving}
      title={`Preço de ${item.productName} nesta unidade`}
      description="O preço da unidade substitui o do catálogo só aqui. Pedidos ainda não existem; o preço vale para consulta e custos."
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={saving}>
            Cancelar
          </Button>
          {item.unitPrice ? (
            <Button variant="outline" onClick={() => void save(null)} disabled={saving}>
              Usar preço do catálogo
            </Button>
          ) : null}
          <Button type="submit" form="menu-price-form" loading={saving} disabled={saving}>
            Salvar preço
          </Button>
        </>
      }
    >
      <form
        id="menu-price-form"
        noValidate
        className="grid gap-4"
        onSubmit={(event) =>
          void handleSubmit((values) => {
            const price = parseUnitPrice(values.price)
            if (price.ok) void save(price.amount)
          })(event)
        }
      >
        {failure ? (
          <Alert variant="error" title="O preço não foi alterado">
            {menuFailureMessage(failure)}
          </Alert>
        ) : null}
        <p className="m-0 text-sm text-fg-muted">
          Preço do catálogo: <Price money={item.catalogPrice} />
        </p>
        <Input
          label="Preço da unidade (R$)"
          required
          inputMode="decimal"
          autoComplete="off"
          helperText="Até duas casas decimais, como 42,90."
          errorMessage={errors.price?.message}
          {...register('price')}
        />
      </form>
    </Modal>
  )
}

/** Pausa (menu.availability): o item continua no cardápio, indisponível, com motivo opcional. */
export function MenuPauseModal({
  scope,
  item,
  onClose,
  onSaved,
}: {
  scope: MenuScope
  item: MenuItem
  onClose: () => void
  onSaved: (item: MenuItem) => void
}) {
  const [reason, setReason] = useState('')
  const [failure, setFailure] = useState<ManagementFailure | null>(null)
  const [saving, setSaving] = useState(false)
  const attempt = useRef<{ key: string; payload: string } | null>(null)
  const trimmed = reason.trim()
  const tooLong = trimmed.length > 120

  async function submit() {
    if (saving || tooLong) return
    const payload = trimmed
    if (attempt.current?.payload !== payload) {
      attempt.current = { key: newIdempotencyKey(), payload }
    }
    setSaving(true)
    setFailure(null)
    const result = await pauseMenuItem(scope, item.id, trimmed || null, attempt.current.key)
    setSaving(false)
    if (!result.ok) {
      setFailure(result.failure)
      return
    }
    onSaved(result.body)
  }

  return (
    <Modal
      open
      onClose={onClose}
      dismissible={!saving}
      size="sm"
      title={`Pausar ${item.productName}`}
      description="O item fica indisponível nesta unidade até ser retomado. Nada é retirado do cardápio."
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={saving}>
            Cancelar
          </Button>
          <Button type="submit" form="menu-pause-form" loading={saving} disabled={saving}>
            Pausar
          </Button>
        </>
      }
    >
      <form
        id="menu-pause-form"
        noValidate
        className="grid gap-4"
        onSubmit={(event) => {
          event.preventDefault()
          void submit()
        }}
      >
        {failure ? (
          <Alert variant="error" title="O item não foi pausado">
            {menuFailureMessage(failure)}
          </Alert>
        ) : null}
        <Input
          label="Motivo"
          showOptional
          maxLength={140}
          autoComplete="off"
          value={reason}
          helperText="Até 120 caracteres, como “acabou o forno”."
          errorMessage={tooLong ? 'Use no máximo 120 caracteres.' : undefined}
          onChange={(event) => setReason(event.target.value)}
        />
      </form>
    </Modal>
  )
}

/**
 * Inclusão de produtos (menu.manage): só produtos ativos, em categoria ativa, que ainda não
 * estão no cardápio da unidade. Até 50 por envio, com Idempotency-Key.
 */
export function AddMenuItemsModal({
  scope,
  onClose,
  onSaved,
}: {
  scope: MenuScope
  onClose: () => void
  onSaved: (items: MenuItem[]) => void
}) {
  const [searchInput, setSearchInput] = useState('')
  const [search, setSearch] = useState('')
  const [selected, setSelected] = useState<string[]>([])
  const [failure, setFailure] = useState<ManagementFailure | null>(null)
  const [saving, setSaving] = useState(false)
  const attempt = useRef<{ key: string; payload: string } | null>(null)

  useEffect(() => {
    const timer = window.setTimeout(() => setSearch(searchInput.trim()), 300)
    return () => window.clearTimeout(timer)
  }, [searchInput])

  const candidates = useRemote(scopeKey(scopeOf(scope), 'menu-candidates', search), (signal) =>
    listMenuCandidates(scope, search, signal),
  )
  const state = candidates.state
  const items =
    state.status === 'ready'
      ? state.data.items
      : state.status === 'loading'
        ? (state.previous?.items ?? null)
        : null

  function toggle(productId: string) {
    setSelected((current) =>
      current.includes(productId)
        ? current.filter((id) => id !== productId)
        : current.length >= MAX_SELECTION
          ? current
          : [...current, productId],
    )
  }

  async function submit() {
    if (saving || selected.length === 0) return
    const payload = JSON.stringify([...selected].sort())
    if (attempt.current?.payload !== payload) {
      attempt.current = { key: newIdempotencyKey(), payload }
    }
    setSaving(true)
    setFailure(null)
    const result = await addMenuItems(scope, selected, attempt.current.key)
    setSaving(false)
    if (!result.ok) {
      setFailure(result.failure)
      return
    }
    onSaved(result.body.items)
  }

  return (
    <Modal
      open
      onClose={onClose}
      dismissible={!saving}
      size="lg"
      title="Incluir produtos no cardápio"
      description="Produtos ativos do catálogo que ainda não estão nesta unidade. Cada um entra no fim da seção da sua categoria, com o preço do catálogo."
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={saving}>
            Cancelar
          </Button>
          <Button
            onClick={() => void submit()}
            loading={saving}
            disabled={saving || selected.length === 0}
          >
            {selected.length > 0 ? `Incluir ${selected.length}` : 'Incluir'}
          </Button>
        </>
      }
    >
      <div className="grid gap-4">
        {failure ? (
          <Alert variant="error" title="Nada foi incluído">
            {menuFailureMessage(failure)}
          </Alert>
        ) : null}
        <SearchInput
          label="Buscar produto ou SKU"
          value={searchInput}
          maxLength={100}
          onChange={(event) => setSearchInput(event.target.value)}
        />
        {state.status === 'failed' ? (
          <Alert variant="error" title="Não foi possível listar os produtos">
            {menuFailureMessage(state.failure)}
          </Alert>
        ) : items === null ? (
          <div aria-label="Carregando produtos" className="grid gap-2">
            <Skeleton className="h-10 w-full" />
            <Skeleton className="h-10 w-full" />
          </div>
        ) : items.length === 0 ? (
          <p className="m-0 text-sm text-fg-muted">
            {search
              ? 'Nenhum produto disponível corresponde à busca.'
              : 'Todos os produtos ativos já estão no cardápio desta unidade.'}
          </p>
        ) : (
          <ul aria-label="Produtos disponíveis" className="m-0 grid list-none gap-1 p-0">
            {items.map((candidate) => (
              <li
                key={candidate.productId}
                className="flex flex-wrap items-center justify-between gap-2 rounded-panels px-2 hover:bg-elevated"
              >
                <Checkbox
                  label={
                    <span>
                      <span className="font-medium">{candidate.name}</span>{' '}
                      <span className="text-sm text-fg-muted">
                        · {candidate.categoryName} · {candidate.sku}
                      </span>
                    </span>
                  }
                  checked={selected.includes(candidate.productId)}
                  disabled={
                    !selected.includes(candidate.productId) && selected.length >= MAX_SELECTION
                  }
                  onChange={() => toggle(candidate.productId)}
                />
                <span className="flex items-center gap-2 text-sm">
                  {candidate.hasRecipe ? null : <Badge tone="warning">sem ficha técnica</Badge>}
                  <Price money={candidate.catalogPrice} />
                </span>
              </li>
            ))}
          </ul>
        )}
        {selected.length >= MAX_SELECTION ? (
          <p className="m-0 text-sm text-fg-muted" role="note">
            Limite de {MAX_SELECTION} produtos por inclusão.
          </p>
        ) : null}
      </div>
    </Modal>
  )
}

function scopeOf(scope: MenuScope) {
  return { organizationId: scope.organizationId, unitId: scope.unitId }
}
