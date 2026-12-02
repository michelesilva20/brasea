import { useRef, useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Alert, Button, Input, Modal, Select, Textarea } from '@brasea/ui'
import {
  createProduct,
  failureMessage,
  updateProduct,
  type CatalogFailure,
  type CatalogScope,
  type Category,
  type Product,
  type ProductDraft,
} from '../catalog-api.ts'
import { parsePrice, toInput } from '../money.ts'
import { newIdempotencyKey } from '../useCatalog.ts'

const SKU = /^[A-Za-z0-9]([A-Za-z0-9._-]{0,30}[A-Za-z0-9])?$/

export const productSchema = z.object({
  name: z
    .string()
    .trim()
    .min(2, 'Use pelo menos 2 caracteres.')
    .max(120, 'Use no máximo 120 caracteres.'),
  sku: z
    .string()
    .trim()
    .min(1, 'Informe o SKU.')
    .max(32, 'Use no máximo 32 caracteres.')
    .regex(SKU, 'Use letras, números, ponto, hífen ou sublinhado, sem espaços.'),
  categoryId: z.string().min(1, 'Escolha uma categoria.'),
  description: z.string().max(500, 'Use no máximo 500 caracteres.'),
  price: z.string().superRefine((value, context) => {
    const parsed = parsePrice(value)
    if (!parsed.ok) context.addIssue({ code: 'custom', message: parsed.message })
  }),
})

export type ProductValues = z.infer<typeof productSchema>

export function ProductFormModal({
  scope,
  product,
  categories,
  onClose,
  onSaved,
}: {
  scope: CatalogScope
  product: Product | null
  categories: Category[]
  onClose: () => void
  onSaved: (product: Product, created: boolean) => void
}) {
  const editing = product !== null
  const [failure, setFailure] = useState<CatalogFailure | null>(null)
  const [saving, setSaving] = useState(false)
  const attempt = useRef<{ key: string; payload: string } | null>(null)
  const selectable = categories.filter(
    (category) => category.status === 'ACTIVE' || category.id === product?.categoryId,
  )
  const {
    register,
    handleSubmit,
    formState: { errors, isDirty },
  } = useForm<ProductValues>({
    resolver: zodResolver(productSchema),
    defaultValues: {
      name: product?.name ?? '',
      sku: product?.sku ?? '',
      categoryId: product?.categoryId ?? selectable[0]?.id ?? '',
      description: product?.description ?? '',
      price: product ? toInput(product.basePrice.amount) : '',
    },
  })

  async function submit(values: ProductValues) {
    if (saving) return
    const price = parsePrice(values.price)
    if (!price.ok) return
    const draft: ProductDraft = {
      name: values.name.trim(),
      sku: values.sku.trim().toUpperCase(),
      categoryId: values.categoryId,
      description: values.description.trim() ? values.description.trim() : null,
      basePrice: { amount: price.amount, currency: 'BRL' },
    }
    const patch = product ? changes(product, draft) : null
    if (product && patch && Object.keys(patch).length === 0) {
      onSaved(product, false)
      return
    }
    setSaving(true)
    setFailure(null)
    const result =
      product && patch
        ? await updateProduct(scope, product, patch)
        : await createProduct(scope, draft, keyFor(draft))
    setSaving(false)
    if (!result.ok) {
      setFailure(result.failure)
      return
    }
    attempt.current = null
    onSaved(result.body, !product)
  }

  /** A mesma chave só é reaproveitada para o mesmo conteúdo (repetição segura). */
  function keyFor(draft: ProductDraft) {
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
      title={editing ? 'Editar produto' : 'Novo produto'}
      description={
        editing
          ? 'A alteração usa a versão que você abriu. Se outra pessoa salvar antes, nada é sobrescrito.'
          : 'O produto entra ativo no catálogo da organização.'
      }
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={saving}>
            Cancelar
          </Button>
          <Button
            type="submit"
            form="product-form"
            loading={saving}
            disabled={saving || (editing && !isDirty)}
          >
            {editing ? 'Salvar alterações' : 'Criar produto'}
          </Button>
        </>
      }
    >
      <form
        id="product-form"
        noValidate
        className="grid gap-4 sm:grid-cols-2"
        onSubmit={(event) => void handleSubmit(submit)(event)}
      >
        {failure ? (
          <div className="sm:col-span-2">
            <Alert variant="error" title="Não foi possível salvar">
              {failureMessage(failure)}
            </Alert>
          </div>
        ) : null}
        <Input
          label="Nome"
          required
          autoComplete="off"
          errorMessage={errors.name?.message}
          containerClassName="sm:col-span-2"
          {...register('name')}
        />
        <Input
          label="SKU"
          required
          autoComplete="off"
          helperText="Único na organização. Salvo em maiúsculas."
          errorMessage={errors.sku?.message}
          {...register('sku')}
        />
        <Input
          label="Preço base (R$)"
          required
          inputMode="decimal"
          autoComplete="off"
          placeholder="0,00"
          helperText="Preço de catálogo. Não é o preço final de cardápio."
          errorMessage={errors.price?.message}
          {...register('price')}
        />
        <div className="sm:col-span-2">
          <Select
            label="Categoria"
            required
            errorMessage={errors.categoryId?.message}
            {...register('categoryId')}
          >
            {selectable.length === 0 ? <option value="">Crie uma categoria antes</option> : null}
            {selectable.map((category) => (
              <option key={category.id} value={category.id}>
                {category.name}
              </option>
            ))}
          </Select>
        </div>
        <div className="sm:col-span-2">
          <Textarea
            label="Descrição"
            showOptional
            rows={3}
            errorMessage={errors.description?.message}
            {...register('description')}
          />
        </div>
      </form>
    </Modal>
  )
}

function changes(product: Product, draft: ProductDraft): Partial<ProductDraft> {
  const patch: Partial<ProductDraft> = {}
  if (draft.name !== product.name) patch.name = draft.name
  if (draft.sku !== product.sku) patch.sku = draft.sku
  if (draft.categoryId !== product.categoryId) patch.categoryId = draft.categoryId
  if (draft.description !== product.description) patch.description = draft.description
  if (draft.basePrice.amount !== product.basePrice.amount) patch.basePrice = draft.basePrice
  return patch
}
