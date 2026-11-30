import { useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { Modal, SearchInput, cn } from '@brasea/ui'
import { filterNavigation, type NavDestination } from '../../../shared/navigation/registry.ts'
import { navigationIcon } from '../navigation-icons.tsx'

const groups = [
  { id: 'navegacao', label: 'Navegação' },
  { id: 'sistema', label: 'Sistema' },
] as const

/**
 * Busca local dos destinos da pré-visualização.
 * Não consulta produtos, pedidos, clientes ou estoque.
 */
export function CommandPalette({ open, onClose }: { open: boolean; onClose: () => void }) {
  const navigate = useNavigate()
  const inputRef = useRef<HTMLInputElement>(null)
  const [query, setQuery] = useState('')
  const [active, setActive] = useState(0)
  const results = filterNavigation(query)
  const selected = results.length === 0 ? 0 : Math.min(active, results.length - 1)
  const current = results[selected]

  const close = () => {
    setQuery('')
    setActive(0)
    onClose()
  }

  const choose = (item: NavDestination) => {
    navigate(item.path)
    close()
  }

  return (
    <Modal
      open={open}
      onClose={close}
      title="Buscar na BRASEA"
      description="Destinos desta pré-visualização."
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
                          tabIndex={-1}
                          className={cn(
                            'flex w-full cursor-pointer items-center gap-3 rounded-cards px-3 py-2 text-left text-sm',
                            isSelected ? 'bg-primary/10 text-primary' : 'text-fg',
                          )}
                          onMouseEnter={() => setActive(index)}
                          onClick={() => choose(item)}
                        >
                          <span aria-hidden="true">{navigationIcon(item.id)}</span>
                          <span className="min-w-0 flex-1">
                            <span className="block font-medium">{item.label}</span>
                            <span className="block truncate text-xs text-fg-muted">
                              {item.availability === 'available' ? 'Disponível' : 'Indisponível'}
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
