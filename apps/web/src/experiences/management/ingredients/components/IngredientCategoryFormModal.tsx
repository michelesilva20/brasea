import { useRef, useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Alert, Button, Input, Modal, Textarea } from '@brasea/ui'
import type { ManagementFailure, ManagementScope } from '../../api.ts'
import { newIdempotencyKey } from '../../useCatalog.ts'
import {
  createIngredientCategory,
  ingredientFailureMessage,
  updateIngredientCategory,
  type IngredientCategory,
  type IngredientCategoryDraft,
} from '../ingredients-api.ts'

export const ingredientCategorySchema = z.object({
  name: z
    .string()
    .trim()
    .min(2, 'Use pelo menos 2 caracteres.')
    .max(80, 'Use no máximo 80 caracteres.'),
  description: z.string().max(500, 'Use no máximo 500 caracteres.'),
})

type Values = z.infer<typeof ingredientCategorySchema>

export function IngredientCategoryFormModal({
  scope,
  category,
  onClose,
  onSaved,
}: {
  scope: ManagementScope
  category: IngredientCategory | null
  onClose: () => void
  onSaved: (category: IngredientCategory, created: boolean) => void
}) {
  const [failure, setFailure] = useState<ManagementFailure | null>(null)
  const [saving, setSaving] = useState(false)
  const attempt = useRef<{ key: string; payload: string } | null>(null)
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<Values>({
    resolver: zodResolver(ingredientCategorySchema),
    defaultValues: { name: category?.name ?? '', description: category?.description ?? '' },
  })

  async function submit(values: Values) {
    if (saving) return
    const draft: IngredientCategoryDraft = {
      name: values.name.trim().replace(/\s+/g, ' '),
      description: values.description.trim() ? values.description.trim() : null,
    }
    let patch: Partial<IngredientCategoryDraft> | null = null
    if (category) {
      patch = {}
      if (draft.name !== category.name) patch.name = draft.name
      if (draft.description !== category.description) patch.description = draft.description
      if (Object.keys(patch).length === 0) {
        onSaved(category, false)
        return
      }
    }
    setSaving(true)
    setFailure(null)
    const result =
      category && patch
        ? await updateIngredientCategory(scope, category, patch)
        : await createIngredientCategory(scope, draft, keyFor(draft))
    setSaving(false)
    if (!result.ok) {
      setFailure(result.failure)
      return
    }
    onSaved(result.body, !category)
  }

  function keyFor(draft: IngredientCategoryDraft) {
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
      title={category ? 'Editar categoria de ingrediente' : 'Nova categoria de ingrediente'}
      description="Categorias de ingrediente organizam os insumos. São independentes das categorias de produto."
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={saving}>
            Cancelar
          </Button>
          <Button
            type="submit"
            form="ingredient-category-form"
            loading={saving}
            disabled={saving}
          >
            {category ? 'Salvar alterações' : 'Criar categoria'}
          </Button>
        </>
      }
    >
      <form
        id="ingredient-category-form"
        noValidate
        className="grid gap-4"
        onSubmit={(event) => void handleSubmit(submit)(event)}
      >
        {failure ? (
          <Alert variant="error" title="Não foi possível salvar">
            {ingredientFailureMessage(failure)}
          </Alert>
        ) : null}
        <Input
          label="Nome"
          required
          autoComplete="off"
          errorMessage={errors.name?.message}
          {...register('name')}
        />
        <Textarea
          label="Descrição"
          showOptional
          rows={3}
          errorMessage={errors.description?.message}
          {...register('description')}
        />
      </form>
    </Modal>
  )
}
