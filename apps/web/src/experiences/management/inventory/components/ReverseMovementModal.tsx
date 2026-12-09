import { useRef, useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Alert, Button, Modal, Textarea } from '@brasea/ui'
import type { ManagementFailure } from '../../api.ts'
import { newIdempotencyKey } from '../../useCatalog.ts'
import {
  inventoryFailureMessage,
  MOVEMENT_TYPES,
  reverseMovement,
  type InventoryScope,
  type StockMovement,
} from '../inventory-api.ts'
import { Quantity } from './InventoryParts.tsx'

const reverseSchema = z.object({
  reason: z
    .string()
    .trim()
    .min(3, 'Descreva o motivo com pelo menos 3 caracteres.')
    .max(280, 'Use no máximo 280 caracteres.'),
})

type ReverseValues = z.infer<typeof reverseSchema>

/** Estorno: nova movimentação de efeito oposto. A original não muda e só é estornada uma vez. */
export function ReverseMovementModal({
  scope,
  movement,
  onClose,
  onReversed,
}: {
  scope: InventoryScope
  movement: StockMovement
  onClose: () => void
  onReversed: (reversal: StockMovement) => void
}) {
  const [failure, setFailure] = useState<ManagementFailure | null>(null)
  const [saving, setSaving] = useState(false)
  const attempt = useRef<{ key: string; payload: string } | null>(null)
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<ReverseValues>({
    resolver: zodResolver(reverseSchema),
    defaultValues: { reason: '' },
  })

  async function submit(values: ReverseValues) {
    if (saving) return
    const reason = values.reason.trim().replace(/\s+/g, ' ')
    if (attempt.current?.payload !== reason) {
      attempt.current = { key: newIdempotencyKey(), payload: reason }
    }
    setSaving(true)
    setFailure(null)
    const result = await reverseMovement(scope, movement.id, reason, attempt.current.key)
    setSaving(false)
    if (!result.ok) {
      setFailure(result.failure)
      return
    }
    onReversed(result.body)
  }

  return (
    <Modal
      open
      size="md"
      onClose={onClose}
      dismissible={!saving}
      title="Estornar movimentação"
      description="O estorno cria um novo registro com o efeito oposto. O registro original continua no histórico."
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={saving}>
            Cancelar
          </Button>
          <Button
            type="submit"
            form="reverse-form"
            variant="destructive"
            loading={saving}
            disabled={saving}
          >
            Estornar
          </Button>
        </>
      }
    >
      <form
        id="reverse-form"
        noValidate
        className="grid gap-4"
        onSubmit={(event) => void handleSubmit(submit)(event)}
      >
        {failure ? (
          <Alert variant="error" title="Nada foi estornado">
            {inventoryFailureMessage(failure)}
          </Alert>
        ) : null}
        <p className="m-0 text-sm">
          {MOVEMENT_TYPES[movement.type].label} de {movement.ingredientName}:{' '}
          <Quantity value={movement.delta} unit={movement.canonicalUnit} signed /> no saldo.
        </p>
        <Textarea
          label="Motivo do estorno"
          required
          rows={2}
          maxLength={280}
          errorMessage={errors.reason?.message}
          {...register('reason')}
        />
      </form>
    </Modal>
  )
}
