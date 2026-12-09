import { useRef, useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Alert, Button, Input, Modal, Select, Textarea } from '@brasea/ui'
import type { ManagementFailure } from '../../api.ts'
import { newIdempotencyKey } from '../../useCatalog.ts'
import { unitLabel, unitsOf, type MeasurementUnit } from '../../ingredients/measurement.ts'
import { normalizeQuantity, quantityIssue } from '../decimal.ts'
import {
  inventoryFailureMessage,
  isInflow,
  MOVEMENT_TYPES,
  recordMovement,
  requiresReason,
  type InventoryScope,
  type MovementDraft,
  type RecordableMovementType,
  type StockBalance,
  type StockMovement,
} from '../inventory-api.ts'
import { Quantity } from './InventoryParts.tsx'

/** Esquema do formulário. Depende dos saldos carregados para saber a dimensão do ingrediente. */
export function movementSchema(items: StockBalance[], types: RecordableMovementType[]) {
  return z
    .object({
      ingredientId: z.string().min(1, 'Escolha o ingrediente.'),
      type: z.enum(['RECEIPT', 'ADJUSTMENT_IN', 'ADJUSTMENT_OUT', 'LOSS', 'COUNT'], {
        message: 'Escolha o tipo de movimentação.',
      }),
      quantity: z.string(),
      unit: z.enum(['MG', 'G', 'KG', 'ML', 'L', 'UNIT'], { message: 'Escolha a unidade.' }),
      reason: z.string().max(280, 'Use no máximo 280 caracteres.'),
    })
    .superRefine((values, context) => {
      if (!types.includes(values.type)) {
        context.addIssue({
          code: 'custom',
          path: ['type'],
          message: 'Este tipo não está autorizado para o seu vínculo.',
        })
      }
      const item = items.find((balance) => balance.ingredientId === values.ingredientId)
      if (!item) return
      if (item.ingredientStatus === 'ARCHIVED' && isInflow(values.type)) {
        context.addIssue({
          code: 'custom',
          path: ['type'],
          message: 'Ingrediente arquivado não recebe entradas.',
        })
      }
      const issue = quantityIssue(
        values.quantity,
        values.unit,
        item.measurementDimension,
        values.type === 'COUNT',
      )
      if (issue) context.addIssue({ code: 'custom', path: ['quantity'], message: issue })
      const reason = values.reason.trim()
      if (requiresReason(values.type) && reason.length < 3) {
        context.addIssue({
          code: 'custom',
          path: ['reason'],
          message: 'Descreva o motivo com pelo menos 3 caracteres.',
        })
      }
    })
}

type MovementValues = z.infer<ReturnType<typeof movementSchema>>

/**
 * Registro de movimentação. Quantidade em texto decimal, numa unidade da dimensão do
 * ingrediente; a contagem informa o total contado e o servidor calcula a diferença sob
 * bloqueio. Os tipos oferecidos seguem a permissão (inventory.manage ou inventory.count).
 */
export function MovementFormModal({
  scope,
  unitName,
  items,
  types,
  initialIngredientId,
  onClose,
  onSaved,
}: {
  scope: InventoryScope
  unitName: string | null
  items: StockBalance[]
  types: RecordableMovementType[]
  initialIngredientId: string | null
  onClose: () => void
  onSaved: (movement: StockMovement) => void
}) {
  const [failure, setFailure] = useState<ManagementFailure | null>(null)
  const [saving, setSaving] = useState(false)
  const attempt = useRef<{ key: string; payload: string } | null>(null)
  const first = items.find((item) => item.ingredientId === initialIngredientId) ?? items[0]
  const {
    register,
    handleSubmit,
    control,
    getValues,
    setValue,
    formState: { errors },
  } = useForm<MovementValues>({
    resolver: zodResolver(movementSchema(items, types)),
    defaultValues: {
      ingredientId: first?.ingredientId ?? '',
      type: types[0] ?? 'COUNT',
      quantity: '',
      unit: first?.baseUnit ?? 'G',
      reason: '',
    },
  })
  const ingredientId = useWatch({ control, name: 'ingredientId' })
  const type = useWatch({ control, name: 'type' })
  const selected = items.find((item) => item.ingredientId === ingredientId) ?? null
  const ingredientField = register('ingredientId')

  async function submit(values: MovementValues) {
    if (saving) return
    const reason = values.reason.trim().replace(/\s+/g, ' ')
    const draft: MovementDraft = {
      ingredientId: values.ingredientId,
      type: values.type,
      quantity: normalizeQuantity(values.quantity),
      unit: values.unit,
      reason: reason ? reason : null,
    }
    setSaving(true)
    setFailure(null)
    const result = await recordMovement(scope, draft, keyFor(draft))
    setSaving(false)
    if (!result.ok) {
      setFailure(result.failure)
      return
    }
    attempt.current = null
    onSaved(result.body)
  }

  /** A mesma chave só é reaproveitada para o mesmo conteúdo (repetição segura). */
  function keyFor(draft: MovementDraft) {
    const payload = JSON.stringify(draft)
    if (attempt.current?.payload !== payload) {
      attempt.current = { key: newIdempotencyKey(), payload }
    }
    return attempt.current.key
  }

  return (
    <Modal
      open
      size="lg"
      onClose={onClose}
      dismissible={!saving}
      title="Registrar movimentação"
      description={`O saldo muda na unidade ${unitName ?? 'selecionada'}, na mesma operação. O registro não é editado depois: correções são feitas por estorno.`}
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={saving}>
            Cancelar
          </Button>
          <Button type="submit" form="movement-form" loading={saving} disabled={saving}>
            Registrar
          </Button>
        </>
      }
    >
      <form
        id="movement-form"
        noValidate
        className="grid gap-4 sm:grid-cols-2"
        onSubmit={(event) => void handleSubmit(submit)(event)}
      >
        {failure ? (
          <div className="sm:col-span-2">
            <Alert variant="error" title="Nada foi registrado">
              {inventoryFailureMessage(failure)}
            </Alert>
          </div>
        ) : null}
        <div className="sm:col-span-2">
          <Select
            label="Ingrediente"
            required
            errorMessage={errors.ingredientId?.message}
            {...ingredientField}
            onChange={(event) => {
              void ingredientField.onChange(event)
              const next = items.find((item) => item.ingredientId === event.target.value)
              if (next && !unitsOf(next.measurementDimension).includes(getValues('unit'))) {
                setValue('unit', next.baseUnit)
              }
            }}
          >
            {items.map((item) => (
              <option key={item.ingredientId} value={item.ingredientId}>
                {item.ingredientName}
                {item.ingredientStatus === 'ARCHIVED' ? ' (arquivado)' : ''}
              </option>
            ))}
          </Select>
        </div>
        {selected ? (
          <p className="m-0 text-sm text-fg-muted sm:col-span-2" aria-live="polite">
            Saldo atual: <Quantity value={selected.onHandInBaseUnit} unit={selected.baseUnit} />
          </p>
        ) : null}
        <Select
          label="Tipo"
          required
          helperText={MOVEMENT_TYPES[type].description}
          errorMessage={errors.type?.message}
          {...register('type')}
        >
          {types.map((value) => (
            <option key={value} value={value}>
              {MOVEMENT_TYPES[value].label}
            </option>
          ))}
        </Select>
        <div className="grid grid-cols-[minmax(0,1fr)_minmax(7rem,auto)] gap-3">
          <Input
            label={type === 'COUNT' ? 'Total contado' : 'Quantidade'}
            required
            inputMode="decimal"
            autoComplete="off"
            errorMessage={errors.quantity?.message}
            {...register('quantity')}
          />
          <Select
            label="Unidade"
            required
            errorMessage={errors.unit?.message}
            {...register('unit')}
          >
            {(selected ? unitsOf(selected.measurementDimension) : []).map(
              (unit: MeasurementUnit) => (
                <option key={unit} value={unit}>
                  {unitLabel(unit)}
                </option>
              ),
            )}
          </Select>
        </div>
        <div className="sm:col-span-2">
          <Textarea
            label="Motivo"
            required={requiresReason(type)}
            showOptional={!requiresReason(type)}
            rows={2}
            maxLength={280}
            errorMessage={errors.reason?.message}
            {...register('reason')}
          />
        </div>
      </form>
    </Modal>
  )
}
