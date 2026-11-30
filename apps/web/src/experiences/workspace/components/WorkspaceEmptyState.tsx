import type { ReactNode } from 'react'
import { EmptyState } from '@brasea/ui'

export function WorkspaceEmptyState({
  title,
  description,
  action,
}: {
  title: string
  description?: string
  action?: ReactNode
}) {
  return <EmptyState title={title} description={description} action={action} />
}
