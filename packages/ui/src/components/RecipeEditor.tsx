import type { KeyboardEvent, ReactNode } from 'react'
import { ArrowDown, ArrowUp, Plus, Trash2 } from 'lucide-react'
import { cn } from '../cn.ts'
import { Button } from './Button.tsx'
import { IconButton } from './IconButton.tsx'
import { Input } from './Input.tsx'
import { Select, Textarea } from './TextControls.tsx'

/**
 * Recipe Editor: componente de assinatura do padrão Structured Editor (MGT-009).
 * Puramente de apresentação: rendimento, tabela de itens, passos reordenáveis por teclado e
 * observações. Quantidades entram e saem como texto; o componente nunca as converte em
 * número. Quem usa decide as opções de ingrediente e de unidade (só as compatíveis) e
 * valida antes de enviar. Em `readOnly`, nada é editável e nenhum botão de escrita aparece.
 */

export type RecipeEditorOption = { value: string; label: string }

export type RecipeEditorIngredient = {
  id: string
  label: string
  /** Unidades aceitas para o ingrediente, já filtradas pela dimensão. */
  units: RecipeEditorOption[]
  /** Ingrediente arquivado: aparece só se já estiver no rascunho. */
  archived?: boolean
}

export type RecipeEditorItem = {
  key: string
  ingredientId: string
  quantity: string
  unit: string
}

export type RecipeEditorStep = { key: string; text: string }

export type RecipeEditorValue = {
  yieldQuantity: string
  yieldUnit: string
  items: RecipeEditorItem[]
  steps: RecipeEditorStep[]
  notes: string
}

export type RecipeEditorErrors = {
  yield?: string | undefined
  items?: string | undefined
  itemErrors?: Record<string, string | undefined>
  stepErrors?: Record<string, string | undefined>
  notes?: string | undefined
}

export interface RecipeEditorProps {
  value: RecipeEditorValue
  onChange: (value: RecipeEditorValue) => void
  ingredients: RecipeEditorIngredient[]
  yieldUnits: RecipeEditorOption[]
  readOnly?: boolean
  errors?: RecipeEditorErrors
  /** Gera chaves estáveis para linhas novas. */
  newKey: () => string
  maxItems?: number
  maxSteps?: number
  className?: string
}

function moved<T>(list: T[], from: number, to: number) {
  if (to < 0 || to >= list.length) return list
  const next = list.slice()
  const [entry] = next.splice(from, 1)
  next.splice(to, 0, entry as T)
  return next
}

function Section({ title, hint, children }: { title: string; hint?: string; children: ReactNode }) {
  return (
    <section className="flex flex-col gap-4" aria-label={title}>
      <div>
        <h3 className="m-0 text-base font-semibold tracking-[-0.01em]">{title}</h3>
        {hint ? <p className="m-0 mt-1 text-sm text-fg-muted">{hint}</p> : null}
      </div>
      {children}
    </section>
  )
}

export function RecipeEditor({
  value,
  onChange,
  ingredients,
  yieldUnits,
  readOnly = false,
  errors = {},
  newKey,
  maxItems = 100,
  maxSteps = 50,
  className,
}: RecipeEditorProps) {
  const byId = new Map(ingredients.map((ingredient) => [ingredient.id, ingredient]))
  const used = new Set(value.items.map((item) => item.ingredientId))
  const patch = (changes: Partial<RecipeEditorValue>) => onChange({ ...value, ...changes })
  const patchItem = (key: string, changes: Partial<RecipeEditorItem>) =>
    patch({
      items: value.items.map((item) => (item.key === key ? { ...item, ...changes } : item)),
    })
  const patchStep = (key: string, text: string) =>
    patch({ steps: value.steps.map((step) => (step.key === key ? { ...step, text } : step)) })
  const moveStep = (index: number, delta: number) =>
    patch({ steps: moved(value.steps, index, index + delta) })

  function onStepKey(event: KeyboardEvent<HTMLTextAreaElement>, index: number) {
    if (!event.altKey) return
    if (event.key === 'ArrowUp' || event.key === 'ArrowDown') {
      event.preventDefault()
      moveStep(index, event.key === 'ArrowUp' ? -1 : 1)
    }
  }

  const yieldLabel = yieldUnits.find((unit) => unit.value === value.yieldUnit)?.label

  return (
    <div className={cn('flex flex-col gap-8', className)} data-recipe-editor="">
      <Section
        title="Rendimento"
        hint="Quanto a ficha produz. Porções e unidades aceitam só números inteiros."
      >
        {readOnly ? (
          <p className="m-0 text-sm">
            {value.yieldQuantity && yieldLabel
              ? `${value.yieldQuantity} ${yieldLabel}`
              : 'Rendimento não informado'}
          </p>
        ) : (
          <div className="grid gap-4 sm:grid-cols-[minmax(0,12rem)_minmax(0,16rem)]">
            <Input
              label="Quantidade do rendimento"
              inputMode="decimal"
              value={value.yieldQuantity}
              onChange={(event) => patch({ yieldQuantity: event.target.value })}
              errorMessage={errors.yield}
            />
            <Select
              label="Unidade do rendimento"
              value={value.yieldUnit}
              onChange={(event) => patch({ yieldUnit: event.target.value })}
            >
              <option value="">Selecione</option>
              {yieldUnits.map((unit) => (
                <option key={unit.value} value={unit.value}>
                  {unit.label}
                </option>
              ))}
            </Select>
          </div>
        )}
      </Section>

      <Section
        title="Ingredientes"
        hint={
          readOnly ? undefined : 'Só ingredientes ativos. A unidade segue a dimensão de cada um.'
        }
      >
        {value.items.length === 0 ? (
          <p className="m-0 text-sm text-fg-muted">Nenhum ingrediente na ficha.</p>
        ) : (
          <ol className="m-0 flex list-none flex-col gap-3 p-0" aria-label="Itens da ficha">
            {value.items.map((item, index) => {
              const ingredient = byId.get(item.ingredientId)
              const units = ingredient?.units ?? []
              const unitLabel = units.find((unit) => unit.value === item.unit)?.label ?? item.unit
              const error = errors.itemErrors?.[item.key]
              if (readOnly) {
                return (
                  <li
                    key={item.key}
                    className="flex flex-wrap items-baseline justify-between gap-2 rounded-panels border border-line px-4 py-3"
                  >
                    <span className="font-medium">
                      {ingredient?.label ?? 'Ingrediente indisponível'}
                      {ingredient?.archived ? (
                        <span className="ml-2 text-xs text-fg-muted">(arquivado)</span>
                      ) : null}
                    </span>
                    <span className="font-mono text-sm">
                      {item.quantity} {unitLabel}
                    </span>
                  </li>
                )
              }
              const choices = ingredients.filter(
                (option) =>
                  option.id === item.ingredientId || (!option.archived && !used.has(option.id)),
              )
              return (
                <li
                  key={item.key}
                  className="grid gap-3 rounded-panels border border-line p-3 sm:grid-cols-[minmax(0,1fr)_9rem_9rem_auto] sm:items-start"
                >
                  <Select
                    label={`Ingrediente ${index + 1}`}
                    value={item.ingredientId}
                    onChange={(event) => {
                      const next = byId.get(event.target.value)
                      patchItem(item.key, {
                        ingredientId: event.target.value,
                        unit: next?.units.some((unit) => unit.value === item.unit)
                          ? item.unit
                          : (next?.units[0]?.value ?? ''),
                      })
                    }}
                  >
                    <option value="">Selecione</option>
                    {choices.map((option) => (
                      <option key={option.id} value={option.id}>
                        {option.archived ? `${option.label} (arquivado)` : option.label}
                      </option>
                    ))}
                  </Select>
                  <Input
                    label={`Quantidade ${index + 1}`}
                    inputMode="decimal"
                    value={item.quantity}
                    onChange={(event) => patchItem(item.key, { quantity: event.target.value })}
                    errorMessage={error}
                  />
                  <Select
                    label={`Unidade ${index + 1}`}
                    value={item.unit}
                    disabled={units.length === 0}
                    onChange={(event) => patchItem(item.key, { unit: event.target.value })}
                  >
                    {units.length === 0 ? <option value="">—</option> : null}
                    {units.map((unit) => (
                      <option key={unit.value} value={unit.value}>
                        {unit.label}
                      </option>
                    ))}
                  </Select>
                  <IconButton
                    className="sm:mt-6"
                    label={`Remover ingrediente ${index + 1}`}
                    icon={<Trash2 size={18} />}
                    onClick={() =>
                      patch({ items: value.items.filter((entry) => entry.key !== item.key) })
                    }
                  />
                </li>
              )
            })}
          </ol>
        )}
        {errors.items ? (
          <p className="m-0 text-sm font-medium text-danger" role="alert">
            {errors.items}
          </p>
        ) : null}
        {readOnly ? null : (
          <Button
            variant="outline"
            className="self-start"
            leftIcon={<Plus aria-hidden="true" size={18} />}
            disabled={value.items.length >= maxItems}
            onClick={() =>
              patch({
                items: [
                  ...value.items,
                  { key: newKey(), ingredientId: '', quantity: '', unit: '' },
                ],
              })
            }
          >
            Adicionar ingrediente
          </Button>
        )}
      </Section>

      <Section
        title="Modo de preparo"
        hint={
          readOnly
            ? undefined
            : 'Um passo por campo. Alt + seta para cima ou para baixo muda a ordem.'
        }
      >
        {value.steps.length === 0 ? (
          <p className="m-0 text-sm text-fg-muted">Nenhum passo descrito.</p>
        ) : (
          <ol className="m-0 flex list-none flex-col gap-3 p-0" aria-label="Passos de preparo">
            {value.steps.map((step, index) =>
              readOnly ? (
                <li key={step.key} className="flex gap-3">
                  <span
                    aria-hidden="true"
                    className="grid size-7 shrink-0 place-items-center rounded-full bg-elevated text-xs font-semibold"
                  >
                    {index + 1}
                  </span>
                  <p className="m-0 text-sm whitespace-pre-line">{step.text}</p>
                </li>
              ) : (
                <li key={step.key} className="grid gap-2 sm:grid-cols-[minmax(0,1fr)_auto]">
                  <Textarea
                    label={`Passo ${index + 1}`}
                    value={step.text}
                    rows={2}
                    onChange={(event) => patchStep(step.key, event.target.value)}
                    onKeyDown={(event) => onStepKey(event, index)}
                    errorMessage={errors.stepErrors?.[step.key]}
                  />
                  <div className="flex gap-1 sm:mt-7 sm:flex-col">
                    <IconButton
                      label={`Mover passo ${index + 1} para cima`}
                      icon={<ArrowUp size={18} />}
                      disabled={index === 0}
                      onClick={() => moveStep(index, -1)}
                    />
                    <IconButton
                      label={`Mover passo ${index + 1} para baixo`}
                      icon={<ArrowDown size={18} />}
                      disabled={index === value.steps.length - 1}
                      onClick={() => moveStep(index, 1)}
                    />
                    <IconButton
                      label={`Remover passo ${index + 1}`}
                      icon={<Trash2 size={18} />}
                      onClick={() =>
                        patch({ steps: value.steps.filter((entry) => entry.key !== step.key) })
                      }
                    />
                  </div>
                </li>
              ),
            )}
          </ol>
        )}
        {readOnly ? null : (
          <Button
            variant="outline"
            className="self-start"
            leftIcon={<Plus aria-hidden="true" size={18} />}
            disabled={value.steps.length >= maxSteps}
            onClick={() => patch({ steps: [...value.steps, { key: newKey(), text: '' }] })}
          >
            Adicionar passo
          </Button>
        )}
      </Section>

      <Section title="Observações">
        {readOnly ? (
          <p className="m-0 text-sm whitespace-pre-line text-fg-muted">
            {value.notes || 'Sem observações.'}
          </p>
        ) : (
          <Textarea
            label="Observações"
            showOptional
            value={value.notes}
            onChange={(event) => patch({ notes: event.target.value })}
            errorMessage={errors.notes}
          />
        )}
      </Section>
    </div>
  )
}
