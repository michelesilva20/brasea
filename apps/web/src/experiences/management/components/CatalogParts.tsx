import type { ReactNode } from 'react'
import { NavLink } from 'react-router'
import { Archive, Pencil, RotateCcw, X } from 'lucide-react'
import {
  Badge,
  Button,
  Card,
  FilterBar,
  SearchInput,
  SegmentedControl,
  Select,
  cn,
} from '@brasea/ui'
import { BLOOM_PETAL_PATH } from '../../authentication/components/graphics/geometry.ts'
import type { CatalogStatus, Category, Product, ProductSort, StatusFilter } from '../catalog-api.ts'
import { formatMoney } from '../money.ts'

/**
 * Placeholder autoral do produto: pétala oficial do Bloom e iniciais sobre a superfície da
 * marca. Não há infraestrutura de imagens homologada; nenhuma foto é buscada ou guardada.
 */
export function ProductArtwork({ name, archived = false }: { name: string; archived?: boolean }) {
  const initials =
    name
      .trim()
      .split(/\s+/)
      .slice(0, 2)
      .map((part) => part[0]?.toLocaleUpperCase('pt-BR') ?? '')
      .join('') || '•'
  return (
    <div
      aria-hidden="true"
      className={cn(
        'relative grid aspect-[16/9] w-full place-items-center overflow-hidden rounded-[1.25rem] bg-[color-mix(in_srgb,var(--brasea-color-creme)_72%,transparent)] dark:bg-[color-mix(in_srgb,var(--brasea-color-carvao)_88%,black)]',
        archived && 'opacity-70 saturate-50',
      )}
    >
      <svg
        viewBox="-80 -80 160 160"
        className="absolute -right-6 -bottom-10 h-[140%] text-[var(--brasea-color-terracota)] opacity-80"
        focusable="false"
      >
        <path d={BLOOM_PETAL_PATH} transform="rotate(90)" fill="currentColor" />
      </svg>
      <svg
        viewBox="-80 -80 160 160"
        className="absolute -top-12 -left-8 h-[110%] text-[var(--brasea-color-brasa)] opacity-25"
        focusable="false"
      >
        <path d={BLOOM_PETAL_PATH} transform="rotate(270)" fill="currentColor" />
      </svg>
      <span className="relative text-2xl font-semibold tracking-[-0.03em] text-[var(--brasea-color-brasa)] dark:text-[var(--brasea-color-creme)]">
        {initials}
      </span>
    </div>
  )
}

export function CatalogStatusBadge({ status }: { status: CatalogStatus }) {
  return (
    <Badge tone={status === 'ACTIVE' ? 'success' : 'neutral'}>
      {status === 'ACTIVE' ? 'Ativo' : 'Arquivado'}
    </Badge>
  )
}

export function ProductPrice({ amount, currency }: { amount: string; currency: string }) {
  return (
    <span className="font-semibold whitespace-nowrap [font-variant-numeric:tabular-nums]">
      {formatMoney(amount, currency)}
    </span>
  )
}

export function ProductActions({
  product,
  canManage,
  onEdit,
  onArchive,
  onReactivate,
}: {
  product: Product
  canManage: boolean
  onEdit: (product: Product) => void
  onArchive: (product: Product) => void
  onReactivate: (product: Product) => void
}) {
  if (!canManage) return null
  return (
    <div className="flex flex-wrap gap-2">
      {product.status === 'ACTIVE' ? (
        <>
          <Button
            variant="secondary"
            leftIcon={<Pencil aria-hidden="true" size={16} />}
            onClick={() => onEdit(product)}
            aria-label={`Editar ${product.name}`}
          >
            Editar
          </Button>
          <Button
            variant="ghost"
            leftIcon={<Archive aria-hidden="true" size={16} />}
            onClick={() => onArchive(product)}
            aria-label={`Arquivar ${product.name}`}
          >
            Arquivar
          </Button>
        </>
      ) : (
        <Button
          variant="secondary"
          leftIcon={<RotateCcw aria-hidden="true" size={16} />}
          onClick={() => onReactivate(product)}
          aria-label={`Reativar ${product.name}`}
        >
          Reativar
        </Button>
      )}
    </div>
  )
}

export function ProductCard({ product, actions }: { product: Product; actions?: ReactNode }) {
  return (
    <Card as="article" variant="interactive" className="flex h-full flex-col gap-4 p-4">
      <ProductArtwork name={product.name} archived={product.status === 'ARCHIVED'} />
      <div className="flex flex-1 flex-col gap-1">
        <div className="flex items-start justify-between gap-3">
          <h3 className="m-0 text-base leading-snug font-semibold">{product.name}</h3>
          <CatalogStatusBadge status={product.status} />
        </div>
        <p className="m-0 text-sm text-fg-muted">{product.categoryName}</p>
        <p className="m-0 font-mono text-xs text-fg-muted">SKU {product.sku}</p>
      </div>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <ProductPrice amount={product.basePrice.amount} currency={product.basePrice.currency} />
        {actions}
      </div>
    </Card>
  )
}

export function CategoryCard({ category, actions }: { category: Category; actions?: ReactNode }) {
  return (
    <Card as="article" variant="interactive" className="flex h-full flex-col gap-3 p-5">
      <div className="flex items-start justify-between gap-3">
        <h2 className="m-0 text-base font-semibold">{category.name}</h2>
        <CatalogStatusBadge status={category.status} />
      </div>
      <p className="m-0 min-h-10 text-sm text-fg-muted">
        {category.description ?? 'Sem descrição.'}
      </p>
      <p className="m-0 text-sm">
        <span className="font-semibold [font-variant-numeric:tabular-nums]">
          {category.activeProductCount}
        </span>{' '}
        {category.activeProductCount === 1 ? 'produto ativo' : 'produtos ativos'}
      </p>
      {actions}
    </Card>
  )
}

export type ViewMode = 'table' | 'cards'

export const SORT_OPTIONS: Array<[ProductSort, string]> = [
  ['name,asc', 'Nome (A–Z)'],
  ['name,desc', 'Nome (Z–A)'],
  ['basePrice,asc', 'Menor preço'],
  ['basePrice,desc', 'Maior preço'],
  ['sku,asc', 'SKU'],
  ['updatedAt,desc', 'Atualização recente'],
]

export function CatalogToolbar({
  search,
  onSearch,
  categories,
  categoryId,
  onCategory,
  status,
  onStatus,
  sort,
  onSort,
  view,
  onView,
  onClear,
  dirty,
}: {
  search: string
  onSearch: (value: string) => void
  categories: Category[]
  categoryId: string
  onCategory: (value: string) => void
  status: StatusFilter
  onStatus: (value: StatusFilter) => void
  sort: ProductSort
  onSort: (value: ProductSort) => void
  view: ViewMode
  onView: (value: ViewMode) => void
  onClear: () => void
  dirty: boolean
}) {
  return (
    <FilterBar label="Filtros do catálogo">
      <div className="grid w-full gap-3 sm:grid-cols-2 lg:grid-cols-[minmax(14rem,1.6fr)_repeat(3,minmax(9rem,1fr))_auto] lg:items-end">
        <SearchInput
          label="Buscar por nome ou SKU"
          value={search}
          maxLength={100}
          onChange={(event) => onSearch(event.target.value)}
        />
        <Select
          label="Categoria"
          value={categoryId}
          onChange={(event) => onCategory(event.target.value)}
        >
          <option value="">Todas</option>
          {categories.map((category) => (
            <option key={category.id} value={category.id}>
              {category.name}
              {category.status === 'ARCHIVED' ? ' (arquivada)' : ''}
            </option>
          ))}
        </Select>
        <Select
          label="Status"
          value={status}
          onChange={(event) => onStatus(event.target.value as StatusFilter)}
        >
          <option value="ACTIVE">Ativos</option>
          <option value="ARCHIVED">Arquivados</option>
          <option value="ALL">Todos</option>
        </Select>
        <Select
          label="Ordenar por"
          value={sort}
          onChange={(event) => onSort(event.target.value as ProductSort)}
        >
          {SORT_OPTIONS.map(([value, label]) => (
            <option key={value} value={value}>
              {label}
            </option>
          ))}
        </Select>
        <div className="flex flex-wrap items-center gap-2 sm:col-span-2 lg:col-span-1">
          <SegmentedControl<ViewMode>
            label="Visualização"
            value={view}
            onChange={onView}
            options={[
              { value: 'table', label: 'Tabela' },
              { value: 'cards', label: 'Cards' },
            ]}
          />
          {dirty ? (
            <Button variant="ghost" leftIcon={<X aria-hidden="true" size={16} />} onClick={onClear}>
              Limpar filtros
            </Button>
          ) : null}
        </div>
      </div>
    </FilterBar>
  )
}

export function ManagementNav() {
  const item = ({ isActive }: { isActive: boolean }) =>
    cn(
      'brasea-halo-focus inline-flex min-h-10 items-center rounded-full px-4 text-sm font-medium transition-colors motion-reduce:transition-none',
      isActive ? 'bg-surface text-primary shadow-sm' : 'text-fg-muted hover:text-fg',
    )
  return (
    <nav aria-label="Management" className="flex w-fit rounded-full bg-elevated/70 p-1">
      <NavLink to="/app/management/products" className={item}>
        Produtos
      </NavLink>
      <NavLink to="/app/management/categories" className={item}>
        Categorias
      </NavLink>
    </nav>
  )
}
