import { useRef, useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Alert, Button, Input, Modal, Select } from '@brasea/ui'
import type { ManagementFailure, ManagementScope } from '../../api.ts'
import { unitLabel, unitsOf } from '../../ingredients/measurement.ts'
import { normalizeQuantity, quantityIssue } from '../../inventory/decimal.ts'
import { parsePrice } from '../../money.ts'
import { newIdempotencyKey } from '../../useCatalog.ts'
import {
  costFailureMessage,
  recordIngredientCost,
  type CostDraft,
  type CostEntry,
  type IngredientCost,
} from '../costs-api.ts'
import { CostReference } from './CostParts.tsx'

const parseAmount = (raw: string) =>
  parsePrice(raw, { subject: 'O valor', missing: 'Informe o valor pago.', allowZero: true })

function costSchema(ingredient: IngredientCost) {
  return z
    .object({
      amount: z.string(),
      quantity: z.string(),
      unit: z.enum(['MG', 'G', 'KG', 'ML', 'L', 'UNIT'], { message: 'Escolha a unidade.' }),
    })
    .superRefine((values, context) => {
      const amount = parseAmount(values.amount)
      if (!amount.ok) {
        context.addIssue({ code: 'custom', path: ['amount'], message: amount.message })
      }
      const issue = quantityIssue(
        values.quantity,
        values.unit,
        ingredient.measurementDimension,
        false,
      )
      if (issue) context.addIssue({ code: 'custom', path: ['quantity'], message: issue })
    })
}

type CostValues = z.infer<ReturnType<typeof costSchema>>

/** Registro de custo: valor pago por uma quantidade. Cada envio cria uma entrada nova. */
export function CostFormModal({
  scope,
  ingredient,
  onClose,
  onSaved,
}: {
  scope: ManagementScope
  ingredient: IngredientCost
  onClose: () => void
  onSaved: (entry: CostEntry) => void
}) {
  const [failure, setFailure] = useState<ManagementFailure | null>(null)
  const [saving, setSaving] = useState(false)
  const attempt = useRef<{ key: string; payload: string } | null>(null)
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<CostValues>({
    resolver: zodResolver(costSchema(ingredient)),
    defaultValues: {
      amount: '',
      quantity: '1',
      unit: ingredient.currentCost?.unit ?? ingredient.baseUnit,
    },
  })

  async function submit(values: CostValues) {
    const amount = parseAmount(values.amount)
    if (saving || !amount.ok) return
    const draft: CostDraft = {
      amount: amount.amount,
      currency: 'BRL',
      quantity: normalizeQuantity(values.quantity),
      unit: values.unit,
    }
    setSaving(true)
    setFailure(null)
    const result = await recordIngredientCost(scope, ingredient.ingredientId, draft, keyFor(draft))
    setSaving(false)
    if (!result.ok) {
      setFailure(result.failure)
      return
    }
    attempt.current = null
    onSaved(result.body)
  }

  /** A mesma chave só é reaproveitada para o mesmo conteúdo (repetição segura). */
  function keyFor(draft: CostDraft) {
    const payload = JSON.stringify(draft)
    if (attempt.current?.payload !== payload) {
      attempt.current = { key: newIdempotencyKey(), payload }
    }
    return attempt.current.key
  }

  return (
    <Modal
      open
      onClose={onClose}
      dismissible={!saving}
      title={`Registrar custo de ${ingredient.ingredientName}`}
      description="Informe quanto você pagou e por qual quantidade. O registro não é editado depois: para corrigir, registre de novo."
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={saving}>
            Cancelar
          </Button>
          <Button type="submit" form="cost-form" loading={saving} disabled={saving}>
            Registrar
          </Button>
        </>
      }
    >
      <form
        id="cost-form"
        noValidate
        className="grid gap-4"
        onSubmit={(event) => void handleSubmit(submit)(event)}
      >
        {failure ? (
          <Alert variant="error" title="Nada foi registrado">
            {costFailureMessage(failure)}
          </Alert>
        ) : null}
        {ingredient.currentCost ? (
          <p className="m-0 text-sm text-fg-muted">
            Custo atual: <CostReference entry={ingredient.currentCost} />
          </p>
        ) : null}
        <Input
          label="Valor pago (R$)"
          required
          inputMode="decimal"
          autoComplete="off"
          errorMessage={errors.amount?.message}
          {...register('amount')}
        />
        <div className="grid grid-cols-[minmax(0,1fr)_minmax(7rem,auto)] gap-3">
          <Input
            label="Quantidade comprada"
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
            {unitsOf(ingredient.measurementDimension).map((unit) => (
              <option key={unit} value={unit}>
                {unitLabel(unit)}
              </option>
            ))}
          </Select>
        </div>
      </form>
    </Modal>
  )
}
