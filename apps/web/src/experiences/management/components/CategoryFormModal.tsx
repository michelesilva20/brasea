import { useRef, useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Alert, Button, Input, Modal, Textarea } from '@brasea/ui'
import {
  createCategory,
  failureMessage,
  updateCategory,
  type CatalogFailure,
  type CatalogScope,
  type Category,
  type CategoryDraft,
} from '../catalog-api.ts'
import { newIdempotencyKey } from '../useCatalog.ts'

export const categorySchema = z.object({
  name: z
    .string()
    .trim()
    .min(2, 'Use pelo menos 2 caracteres.')
    .max(80, 'Use no máximo 80 caracteres.'),
  description: z.string().max(500, 'Use no máximo 500 caracteres.'),
})

type CategoryValues = z.infer<typeof categorySchema>

export function CategoryFormModal({
  scope,
  category,
  onClose,
  onSaved,
}: {
  scope: CatalogScope
  category: Category | null
  onClose: () => void
  onSaved: (category: Category, created: boolean) => void
}) {
  const [failure, setFailure] = useState<CatalogFailure | null>(null)
  const [saving, setSaving] = useState(false)
  const attempt = useRef<{ key: string; payload: string } | null>(null)
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<CategoryValues>({
    resolver: zodResolver(categorySchema),
    defaultValues: { name: category?.name ?? '', description: category?.description ?? '' },
  })

  async function submit(values: CategoryValues) {
    if (saving) return
    const draft: CategoryDraft = {
      name: values.name.trim().replace(/\s+/g, ' '),
      description: values.description.trim() ? values.description.trim() : null,
    }
    let patch: Partial<CategoryDraft> | null = null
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
        ? await updateCategory(scope, category, patch)
        : await createCategory(scope, draft, keyFor(draft))
    setSaving(false)
    if (!result.ok) {
      setFailure(result.failure)
      return
    }
    onSaved(result.body, !category)
  }

  function keyFor(draft: CategoryDraft) {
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
      title={category ? 'Editar categoria' : 'Nova categoria'}
      description="Categorias organizam os produtos comercializáveis da organização."
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={saving}>
            Cancelar
          </Button>
          <Button type="submit" form="category-form" loading={saving} disabled={saving}>
            {category ? 'Salvar alterações' : 'Criar categoria'}
          </Button>
        </>
      }
    >
      <form
        id="category-form"
        noValidate
        className="grid gap-4"
        onSubmit={(event) => void handleSubmit(submit)(event)}
      >
        {failure ? (
          <Alert variant="error" title="Não foi possível salvar">
            {failureMessage(failure)}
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
