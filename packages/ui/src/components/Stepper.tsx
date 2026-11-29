import { Check, CircleAlert } from 'lucide-react'
import { cn } from '../cn.ts'

export type StepState = 'pending' | 'current' | 'completed' | 'error' | 'disabled'

export interface StepItem {
  id: string
  title: string
  description?: string
  state: StepState
}

const labels: Record<StepState, string> = {
  pending: 'pendente',
  current: 'etapa atual',
  completed: 'concluída',
  error: 'com erro',
  disabled: 'indisponível',
}

/** Progresso de um fluxo. A cor acompanha um texto de estado. */
export function Stepper({ steps, label = 'Etapas' }: { steps: StepItem[]; label?: string }) {
  return (
    <ol aria-label={label} className="m-0 flex list-none flex-col gap-4 p-0 sm:flex-row sm:gap-6">
      {steps.map((step, index) => (
        <li
          key={step.id}
          className="flex min-w-0 flex-1 items-start gap-3"
          aria-current={step.state === 'current' ? 'step' : undefined}
        >
          <span
            aria-hidden="true"
            className={cn(
              'grid size-8 shrink-0 place-items-center rounded-full text-sm font-semibold',
              step.state === 'current' && 'bg-primary text-on-primary',
              step.state === 'completed' && 'bg-success/15 text-success',
              step.state === 'error' && 'bg-danger/12 text-danger',
              step.state === 'pending' && 'bg-elevated text-fg-muted',
              step.state === 'disabled' && 'bg-disabled-bg text-disabled-fg',
            )}
          >
            {step.state === 'completed' ? (
              <Check size={16} />
            ) : step.state === 'error' ? (
              <CircleAlert size={16} />
            ) : (
              index + 1
            )}
          </span>
          <span className="min-w-0">
            <span className="block text-sm font-semibold">
              {step.title}
              <span className="sr-only">, {labels[step.state]}</span>
            </span>
            {step.description ? (
              <span className="mt-0.5 block text-xs text-fg-muted">{step.description}</span>
            ) : null}
          </span>
        </li>
      ))}
    </ol>
  )
}

export function ProgressIndicator({ value, label }: { value: number; label: string }) {
  const clamped = Math.min(100, Math.max(0, value))
  return (
    <div>
      <div className="mb-1.5 flex justify-between text-xs font-medium text-fg-muted">
        <span>{label}</span>
        <span>{clamped}%</span>
      </div>
      <div
        role="progressbar"
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={clamped}
        aria-label={label}
        className="h-2 overflow-hidden rounded-full bg-elevated"
      >
        <div className="h-full rounded-full bg-primary" style={{ width: `${clamped}%` }} />
      </div>
    </div>
  )
}
