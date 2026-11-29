import type { ReactNode } from 'react'
import { Heading, Text } from './Typography.tsx'
import { EmptyState, ErrorState } from './States.tsx'
import { Skeleton } from './Skeleton.tsx'
import { cn } from '../cn.ts'

export function PageContainer({
  children,
  className,
}: {
  children: ReactNode
  className?: string
}) {
  return (
    <div className={cn('mx-auto flex w-full max-w-[96rem] flex-col gap-5', className)}>
      {children}
    </div>
  )
}

export function PageHeader({
  eyebrow,
  title,
  description,
  actions,
}: {
  eyebrow?: string
  title: string
  description?: string
  actions?: ReactNode
}) {
  return (
    <header className="flex flex-wrap items-end justify-between gap-4">
      <div className="flex flex-col gap-2">
        {eyebrow ? <Text variant="overline">{eyebrow}</Text> : null}
        <Heading as="h1" size="title">
          {title}
        </Heading>
        {description ? <Text variant="lead">{description}</Text> : null}
      </div>
      {actions}
    </header>
  )
}

export function SectionHeader({ title, action }: { title: string; action?: ReactNode }) {
  return (
    <div className="flex items-center justify-between gap-3">
      <h2 className="m-0 text-base font-semibold tracking-[-0.01em]">{title}</h2>
      {action}
    </div>
  )
}

export function FilterBar({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div role="group" aria-label={label} className="flex flex-wrap items-center gap-3">
      {children}
    </div>
  )
}

export function ActionBar({ children }: { children: ReactNode }) {
  return <div className="flex flex-wrap items-center justify-end gap-3">{children}</div>
}

export function ContentGrid({ children, className }: { children: ReactNode; className?: string }) {
  return <div className={cn('grid gap-5 lg:grid-cols-2', className)}>{children}</div>
}

export interface DataColumn<T> {
  key: string
  header: string
  cell: (row: T) => ReactNode
}

export function DataTable<T>({
  caption,
  columns,
  rows,
  getRowKey,
  empty,
}: {
  caption: string
  columns: DataColumn<T>[]
  rows: T[]
  getRowKey: (row: T) => string
  empty?: ReactNode
}) {
  if (rows.length === 0) {
    return <>{empty ?? <EmptyState title="Nenhum registro" />}</>
  }
  return (
    <div className="overflow-x-auto">
      <table className="w-full border-collapse text-left text-sm">
        <caption className="sr-only">{caption}</caption>
        <thead>
          <tr className="border-b border-line text-fg-muted">
            {columns.map((column) => (
              <th key={column.key} scope="col" className="px-3 py-2 font-medium">
                {column.header}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={getRowKey(row)} className="border-b border-line/70">
              {columns.map((column) => (
                <td key={column.key} className="px-3 py-3">
                  {column.cell(row)}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

export function EmptyPageState(props: { title: string; description?: string; action?: ReactNode }) {
  return <EmptyState {...props} />
}

export function PageLoadingState({ label = 'Carregando' }: { label?: string }) {
  return (
    <div aria-busy="true" aria-label={label} className="flex flex-col gap-3">
      <Skeleton className="h-8 w-48" />
      <Skeleton className="h-24 w-full" />
      <Skeleton className="h-24 w-full" />
    </div>
  )
}

export function PageErrorState(props: {
  title: string
  description?: string
  onRetry?: () => void
}) {
  return <ErrorState {...props} />
}
