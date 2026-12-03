import { useRef, useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Alert, Button, Input, Modal, Select, Textarea } from '@brasea/ui'
import type { ManagementFailure, ManagementScope } from '../../api.ts'
import { newIdempotencyKey } from '../../useCatalog.ts'
import {
  createIngredient,
  ingredientFailureMessage,
  updateIngredient,
  type Ingredient,
  type IngredientCategory,
  type IngredientChanges,
  type IngredientDraft,
} from '../ingredients-api.ts'
import {
  CANONICAL_UNIT,
  DIMENSIONS,
  dimensionLabel,
  isCompatible,
  unitLabel,
  unitsOf,
  type MeasurementDimension,
  type MeasurementUnit,
} from '../measurement.ts'

const CODE = /^[A-Za-z0-9](?:[A-Za-z0-9._-]{0,30}[A-Za-z0-9])?$/

export const ingredientSchema = z
  .object({
    name: z
      .string()
      .trim()
      .min(2, 'Use pelo menos 2 caracteres.')
      .max(120, 'Use no máximo 120 caracteres.'),
    code: z
      .string()
      .trim()
      .max(32, 'Use no máximo 32 caracteres.')
      .refine(
        (value) => value === '' || CODE.test(value),
        'Use letras, números, ponto, hífen ou sublinhado, sem espaços.',
      ),
    categoryId: z.string(),
    description: z.string().max(500, 'Use no máximo 500 caracteres.'),
    measurementDimension: z.enum(['MASS', 'VOLUME', 'COUNT'], {
      message: 'Escolha a dimensão de medida.',
    }),
    baseUnit: z.enum(['MG', 'G', 'KG', 'ML', 'L', 'UNIT'], {
      message: 'Escolha a unidade base.',
    }),
  })
  .superRefine((values, context) => {
    if (!isCompatible(values.measurementDimension, values.baseUnit)) {
      context.addIssue({
        code: 'custom',
        path: ['baseUnit'],
        message: `Escolha uma unidade de ${dimensionLabel(values.measurementDimension).toLocaleLowerCase('pt-BR')}.`,
      })
    }
  })

export type IngredientValues = z.infer<typeof ingredientSchema>

/**
 * Cadastro de ingrediente. A dimensão restringe as unidades oferecidas e não muda depois da
 * criação; na edição, só unidades da mesma dimensão aparecem. Sem estoque, custo ou fornecedor.
 */
export function IngredientFormModal({
  scope,
  ingredient,
  categories,
  onClose,
  onSaved,
}: {
  scope: ManagementScope
  ingredient: Ingredient | null
  categories: IngredientCategory[]
  onClose: () => void
  onSaved: (ingredient: Ingredient, created: boolean) => void
}) {
  const editing = ingredient !== null
  const [failure, setFailure] = useState<ManagementFailure | null>(null)
  const [saving, setSaving] = useState(false)
  const attempt = useRef<{ key: string; payload: string } | null>(null)
  const selectable = categories.filter(
    (category) => category.status === 'ACTIVE' || category.id === ingredient?.categoryId,
  )
  const {
    register,
    handleSubmit,
    control,
    getValues,
    setValue,
    formState: { errors, isDirty },
  } = useForm<IngredientValues>({
    resolver: zodResolver(ingredientSchema),
    defaultValues: {
      name: ingredient?.name ?? '',
      code: ingredient?.code ?? '',
      categoryId: ingredient?.categoryId ?? '',
      description: ingredient?.description ?? '',
      measurementDimension: ingredient?.measurementDimension ?? 'MASS',
      baseUnit: ingredient?.baseUnit ?? CANONICAL_UNIT.MASS,
    },
  })
  const dimension = useWatch({ control, name: 'measurementDimension' })
  const dimensionField = register('measurementDimension')

  async function submit(values: IngredientValues) {
    if (saving) return
    const draft: IngredientDraft = {
      name: values.name.trim().replace(/\s+/g, ' '),
      code: values.code.trim() ? values.code.trim().toUpperCase() : null,
      categoryId: values.categoryId || null,
      description: values.description.trim() ? values.description.trim() : null,
      measurementDimension: values.measurementDimension,
      baseUnit: values.baseUnit,
    }
    const patch = ingredient ? changes(ingredient, draft) : null
    if (ingredient && patch && Object.keys(patch).length === 0) {
      onSaved(ingredient, false)
      return
    }
    setSaving(true)
    setFailure(null)
    const result =
      ingredient && patch
        ? await updateIngredient(scope, ingredient, patch)
        : await createIngredient(scope, draft, keyFor(draft))
    setSaving(false)
    if (!result.ok) {
      setFailure(result.failure)
      return
    }
    attempt.current = null
    onSaved(result.body, !ingredient)
  }

  /** A mesma chave só é reaproveitada para o mesmo conteúdo (repetição segura). */
  function keyFor(draft: IngredientDraft) {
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
      title={editing ? 'Editar ingrediente' : 'Novo ingrediente'}
      description={
        editing
          ? 'A alteração usa a versão que você abriu. Se outra pessoa salvar antes, nada é sobrescrito.'
          : 'O ingrediente entra ativo no cadastro da organização. Estoque e custo ficam fora deste cadastro.'
      }
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={saving}>
            Cancelar
          </Button>
          <Button
            type="submit"
            form="ingredient-form"
            loading={saving}
            disabled={saving || (editing && !isDirty)}
          >
            {editing ? 'Salvar alterações' : 'Criar ingrediente'}
          </Button>
        </>
      }
    >
      <form
        id="ingredient-form"
        noValidate
        className="grid gap-4 sm:grid-cols-2"
        onSubmit={(event) => void handleSubmit(submit)(event)}
      >
        {failure ? (
          <div className="sm:col-span-2">
            <Alert variant="error" title="Não foi possível salvar">
              {ingredientFailureMessage(failure)}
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
          label="Código"
          showOptional
          autoComplete="off"
          helperText="Único na organização quando informado. Salvo em maiúsculas."
          errorMessage={errors.code?.message}
          {...register('code')}
        />
        <Select
          label="Categoria"
          showOptional
          errorMessage={errors.categoryId?.message}
          {...register('categoryId')}
        >
          <option value="">Sem categoria</option>
          {selectable.map((category) => (
            <option key={category.id} value={category.id}>
              {category.name}
              {category.status === 'ARCHIVED' ? ' (arquivada)' : ''}
            </option>
          ))}
        </Select>
        {ingredient ? (
          <Input
            label="Dimensão de medida"
            readOnly
            value={dimensionLabel(ingredient.measurementDimension)}
            helperText="Definida na criação e imutável. A unidade base muda só dentro dela."
          />
        ) : (
          <Select
            label="Dimensão de medida"
            required
            helperText={DIMENSIONS.find((item) => item.value === dimension)?.description ?? ''}
            errorMessage={errors.measurementDimension?.message}
            {...dimensionField}
            onChange={(event) => {
              void dimensionField.onChange(event)
              const next = event.target.value as MeasurementDimension
              const current = getValues('baseUnit')
              if (!isCompatible(next, current)) {
                setValue('baseUnit', CANONICAL_UNIT[next], { shouldDirty: true })
              }
            }}
          >
            {DIMENSIONS.map((item) => (
              <option key={item.value} value={item.value}>
                {item.label}
              </option>
            ))}
          </Select>
        )}
        <Select
          label="Unidade base"
          required
          helperText="Unidade em que o ingrediente é registrado. Sem quantidade neste cadastro."
          errorMessage={errors.baseUnit?.message}
          {...register('baseUnit')}
        >
          {unitsOf(dimension).map((unit: MeasurementUnit) => (
            <option key={unit} value={unit}>
              {unitLabel(unit)}
            </option>
          ))}
        </Select>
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

function changes(ingredient: Ingredient, draft: IngredientDraft): IngredientChanges {
  const patch: IngredientChanges = {}
  if (draft.name !== ingredient.name) patch.name = draft.name
  if (draft.code !== ingredient.code) patch.code = draft.code
  if (draft.categoryId !== ingredient.categoryId) patch.categoryId = draft.categoryId
  if (draft.description !== ingredient.description) patch.description = draft.description
  if (draft.baseUnit !== ingredient.baseUnit) patch.baseUnit = draft.baseUnit
  return patch
}
