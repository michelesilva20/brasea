import { useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { Modal, SearchInput, cn } from '@brasea/ui'
import { filterNavigation } from '../../../shared/navigation/registry.ts'
import type { CommandEntry } from '../catalog.ts'
import { experienceIcon, navigationIcon } from '../navigation-icons.tsx'

const groups = [
  { id: 'navegacao', label: 'Navegação' },
  { id: 'sistema', label: 'Sistema' },
] as const

function previewEntries(query: string): CommandEntry[] {
  return filterNavigation(query).map((item) => ({
    id: item.id,
    label: item.label,
    description: item.description,
    path: item.path,
    group: item.group,
    status: item.availability === 'available' ? 'Disponível' : 'Indisponível',
    executable: true,
  }))
}

function filterEntries(entries: CommandEntry[], query: string) {
  const term = query.trim().toLocaleLowerCase('pt-BR')
  if (!term) return entries
  return entries.filter((item) =>
    `${item.label} ${item.description}`.toLocaleLowerCase('pt-BR').includes(term),
  )
}

/**
 * Busca local. Sem `entries`, lista a pré-visualização.
 * Com `entries`, lista só o catálogo autorizado da sessão.
 */
export function CommandPalette({
  open,
  onClose,
  entries,
}: {
  open: boolean
  onClose: () => void
  entries?: CommandEntry[]
}) {
  const navigate = useNavigate()
  const inputRef = useRef<HTMLInputElement>(null)
  const [query, setQuery] = useState('')
  const [active, setActive] = useState(0)
  const results = entries ? filterEntries(entries, query) : previewEntries(query)
  const selected = results.length === 0 ? 0 : Math.min(active, results.length - 1)
  const current = results[selected]

  const close = () => {
    setQuery('')
    setActive(0)
    onClose()
  }

  const choose = (item: CommandEntry) => {
    if (!item.executable || !item.path) return
    navigate(item.path)
    close()
  }

  return (
    <Modal
      open={open}
      onClose={close}
      title="Buscar na BRASEA"
      description={
        entries ? 'Destinos autorizados nesta sessão.' : 'Destinos desta pré-visualização.'
      }
      size="md"
      initialFocusRef={inputRef}
      footer={
        <p className="m-0 mr-auto text-xs text-fg-muted">
          Setas para mover · Enter abre · Esc fecha
        </p>
      }
    >
      <SearchInput
        ref={inputRef}
        label="Buscar destino"
        value={query}
        autoComplete="off"
        role="combobox"
        aria-expanded={open}
        aria-controls="command-results"
        aria-autocomplete="list"
        aria-activedescendant={current ? `command-option-${current.id}` : undefined}
        onChange={(event) => {
          setQuery(event.target.value)
          setActive(0)
        }}
        onKeyDown={(event) => {
          if (event.key === 'Escape') {
            event.preventDefault()
            return
          }
          if (event.key === 'ArrowDown') {
            event.preventDefault()
            setActive((index) => Math.min(index + 1, Math.max(results.length - 1, 0)))
            return
          }
          if (event.key === 'ArrowUp') {
            event.preventDefault()
            setActive((index) => Math.max(index - 1, 0))
            return
          }
          if (event.key === 'Enter' && current) {
            event.preventDefault()
            choose(current)
          }
        }}
      />
      <div
        id="command-results"
        role="listbox"
        aria-label="Destinos"
        className="mt-4 flex flex-col gap-3"
      >
        {results.length === 0 ? (
          <p role="status" className="m-0 text-sm text-fg-muted">
            Nenhum destino encontrado.
          </p>
        ) : (
          groups.map((group) => {
            const items = results.filter((item) => item.group === group.id)
            if (items.length === 0) return null
            return (
              <div key={group.id}>
                <p className="m-0 mb-1 text-xs font-medium text-fg-muted">{group.label}</p>
                <ul className="m-0 flex list-none flex-col gap-1 p-0">
                  {items.map((item) => {
                    const index = results.indexOf(item)
                    const isSelected = index === selected
                    return (
                      <li key={item.id}>
                        <button
                          type="button"
                          id={`command-option-${item.id}`}
                          role="option"
                          aria-selected={isSelected}
                          aria-disabled={item.executable ? undefined : true}
                          tabIndex={-1}
                          className={cn(
                            'flex w-full items-center gap-3 rounded-cards px-3 py-2 text-left text-sm',
                            item.executable ? 'cursor-pointer' : 'cursor-default',
                            isSelected ? 'bg-primary/10 text-primary' : 'text-fg',
                          )}
                          onMouseEnter={() => setActive(index)}
                          onClick={() => choose(item)}
                        >
                          <span aria-hidden="true">
                            {entries ? experienceIcon(item.id) : navigationIcon(item.id)}
                          </span>
                          <span className="min-w-0 flex-1">
                            <span className="block font-medium">{item.label}</span>
                            <span className="block truncate text-xs text-fg-muted">
                              {item.status}
                            </span>
                          </span>
                        </button>
                      </li>
                    )
                  })}
                </ul>
              </div>
            )
          })
        )}
      </div>
    </Modal>
  )
}
