import { cn } from '../cn.ts'

export interface SegmentedOption<T extends string> {
  value: T
  label: string
}

/** Controle segmentado no formato já usado no gráfico da Visão geral. */
export function SegmentedControl<T extends string>({
  label,
  value,
  options,
  onChange,
}: {
  label: string
  value: T
  options: SegmentedOption<T>[]
  onChange: (value: T) => void
}) {
  return (
    <div role="group" aria-label={label} className="flex rounded-full bg-elevated/70 p-1">
      {options.map((option) => {
        const selected = option.value === value
        return (
          <button
            key={option.value}
            type="button"
            aria-pressed={selected}
            onClick={() => onChange(option.value)}
            className={cn(
              'brasea-halo-focus min-h-9 rounded-full px-4 text-[0.8125rem] font-medium transition-colors motion-reduce:transition-none',
              selected
                ? 'bg-surface text-primary shadow-[0_6px_14px_-8px_color-mix(in_srgb,var(--brasea-color-carvao)_45%,transparent)]'
                : 'text-fg-muted hover:text-fg',
            )}
          >
            {option.label}
          </button>
        )
      })}
    </div>
  )
}

export function ButtonGroup({ children, label }: { children: React.ReactNode; label: string }) {
  return (
    <div role="group" aria-label={label} className="inline-flex flex-wrap gap-2">
      {children}
    </div>
  )
}
