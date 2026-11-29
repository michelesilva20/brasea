import { useState, type ReactNode } from 'react'
import { Button } from './Button.tsx'
import { Stepper, type StepItem, type StepState } from './Stepper.tsx'

export interface WizardStep<T> {
  id: string
  title: string
  description?: string
  validate?: (values: T) => string | null
  content: (api: { values: T; patch: (partial: Partial<T>) => void }) => ReactNode
}

/**
 * Fluxo em etapas. Os valores permanecem enquanto o usuário volta e avança.
 * A validação é por etapa. Um envio em processamento não dispara outro.
 */
export function Wizard<T extends object>({
  steps,
  initialValues,
  onComplete,
  onCancel,
  completeLabel = 'Confirmar',
}: {
  steps: WizardStep<T>[]
  initialValues: T
  onComplete: (values: T) => Promise<void> | void
  onCancel?: () => void
  completeLabel?: string
}) {
  const [index, setIndex] = useState(0)
  const [values, setValues] = useState(initialValues)
  const [error, setError] = useState<string | null>(null)
  const [processing, setProcessing] = useState(false)
  const step = steps[index]
  const last = index === steps.length - 1

  if (!step) return null

  const patch = (partial: Partial<T>) => setValues((current) => ({ ...current, ...partial }))

  const states = (): StepItem[] =>
    steps.map((item, itemIndex) => {
      let state: StepState = 'pending'
      if (itemIndex === index && error) state = 'error'
      else if (itemIndex === index) state = 'current'
      else if (itemIndex < index) state = 'completed'
      return { id: item.id, title: item.title, description: item.description, state }
    })

  const goNext = async () => {
    if (processing) return
    const message = step.validate?.(values) ?? null
    if (message) {
      setError(message)
      return
    }
    setError(null)
    if (!last) {
      setIndex((current) => current + 1)
      return
    }
    setProcessing(true)
    try {
      await onComplete(values)
    } finally {
      setProcessing(false)
    }
  }

  return (
    <div className="flex flex-col gap-6">
      <Stepper steps={states()} />
      <div>{step.content({ values, patch })}</div>
      {error ? (
        <p role="alert" className="m-0 text-sm text-danger">
          {error}
        </p>
      ) : null}
      <div className="flex flex-wrap items-center justify-between gap-3">
        {onCancel ? (
          <Button variant="ghost" onClick={onCancel} disabled={processing}>
            Cancelar
          </Button>
        ) : (
          <span />
        )}
        <div className="flex gap-2">
          <Button
            variant="outline"
            disabled={index === 0 || processing}
            onClick={() => {
              setError(null)
              setIndex((current) => current - 1)
            }}
          >
            Voltar
          </Button>
          <Button loading={processing} onClick={() => void goNext()}>
            {last ? completeLabel : 'Avançar'}
          </Button>
        </div>
      </div>
    </div>
  )
}
