import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { Archive, Droplets, Hash, Pencil, RotateCcw, Scale, X } from 'lucide-react'
import {
  Badge,
  Button,
  Card,
  ErrorState,
  FilterBar,
  SearchInput,
  SegmentedControl,
  Select,
  cn,
} from '@brasea/ui'
import type { ManagementFailure, StatusFilter } from '../../api.ts'
import { CatalogStatusBadge } from '../../components/CatalogParts.tsx'
import {
  ingredientFailureMessage,
  type Ingredient,
  type IngredientCategory,
  type IngredientSort,
} from '../ingredients-api.ts'
import {
  DIMENSIONS,
  dimensionLabel,
  isDimension,
  isUnit,
  unitLabel,
  unitSymbol,
  unitsOf,
  type MeasurementDimension,
  type MeasurementUnit,
} from '../measurement.ts'

const DIMENSION_ICON: Record<MeasurementDimension, typeof Scale> = {
  MASS: Scale,
  VOLUME: Droplets,
  COUNT: Hash,
}

/** Marca autoral da dimensão: ícone sobre a superfície da marca. Nenhuma foto. */
export function DimensionMark({
  dimension,
  archived = false,
  className,
}: {
  dimension: MeasurementDimension
  archived?: boolean
  className?: string
}) {
  const Icon = DIMENSION_ICON[dimension]
  return (
    <span
      aria-hidden="true"
      className={cn(
        'grid size-11 shrink-0 place-items-center rounded-[0.875rem] bg-[color-mix(in_srgb,var(--brasea-color-creme)_80%,transparent)] text-[var(--brasea-color-brasa)] dark:bg-[color-mix(in_srgb,var(--brasea-color-terracota)_22%,transparent)] dark:text-[var(--brasea-color-creme)]',
        archived && 'opacity-70 saturate-50',
        className,
      )}
    >
      <Icon size={20} strokeWidth={1.75} />
    </span>
  )
}

/** Dimensão e unidade base, lidas em conjunto: "Massa · kg". */
export function MeasureLabel({ ingredient }: { ingredient: Ingredient }) {
  return (
    <span className="inline-flex items-center gap-2 whitespace-nowrap">
      <span>{dimensionLabel(ingredient.measurementDimension)}</span>
      <span aria-hidden="true" className="text-fg-muted">
        ·
      </span>
      <span
        className="font-mono text-xs font-semibold"
        title={unitLabel(ingredient.baseUnit)}
        aria-label={`Unidade base ${unitLabel(ingredient.baseUnit)}`}
      >
        {unitSymbol(ingredient.baseUnit)}
      </span>
    </span>
  )
}

export function IngredientActions({
  ingredient,
  canManage,
  onEdit,
  onArchive,
  onReactivate,
}: {
  ingredient: Ingredient
  canManage: boolean
  onEdit: (ingredient: Ingredient) => void
  onArchive: (ingredient: Ingredient) => void
  onReactivate: (ingredient: Ingredient) => void
}) {
  if (!canManage) return null
  return (
    <div className="flex flex-wrap gap-2">
      {ingredient.status === 'ACTIVE' ? (
        <>
          <Button
            variant="secondary"
            leftIcon={<Pencil aria-hidden="true" size={16} />}
            onClick={() => onEdit(ingredient)}
            aria-label={`Editar ${ingredient.name}`}
          >
            Editar
          </Button>
          <Button
            variant="ghost"
            leftIcon={<Archive aria-hidden="true" size={16} />}
            onClick={() => onArchive(ingredient)}
            aria-label={`Arquivar ${ingredient.name}`}
          >
            Arquivar
          </Button>
        </>
      ) : (
        <Button
          variant="secondary"
          leftIcon={<RotateCcw aria-hidden="true" size={16} />}
          onClick={() => onReactivate(ingredient)}
          aria-label={`Reativar ${ingredient.name}`}
        >
          Reativar
        </Button>
      )}
    </div>
  )
}

export function IngredientCard({
  ingredient,
  actions,
}: {
  ingredient: Ingredient
  actions?: ReactNode
}) {
  const archived = ingredient.status === 'ARCHIVED'
  return (
    <Card as="article" variant="interactive" className="flex h-full flex-col gap-4 p-4">
      <div className="flex items-start gap-3">
        <DimensionMark dimension={ingredient.measurementDimension} archived={archived} />
        <div className="flex min-w-0 flex-1 flex-col gap-1">
          <div className="flex items-start justify-between gap-3">
            <h3 className="m-0 text-base leading-snug font-semibold break-words">
              {ingredient.name}
            </h3>
            <CatalogStatusBadge status={ingredient.status} />
          </div>
          <p className="m-0 text-sm text-fg-muted">
            {ingredient.categoryName ?? 'Sem categoria'}
          </p>
        </div>
      </div>
      <dl className="m-0 grid grid-cols-2 gap-3 text-sm">
        <div>
          <dt className="text-xs text-fg-muted">Medida</dt>
          <dd className="m-0 font-medium">
            <MeasureLabel ingredient={ingredient} />
          </dd>
        </div>
        <div>
          <dt className="text-xs text-fg-muted">Código</dt>
          <dd className="m-0 font-mono text-xs font-medium">{ingredient.code ?? '—'}</dd>
        </div>
      </dl>
      {ingredient.description ? (
        <p className="m-0 line-clamp-2 text-sm text-fg-muted">{ingredient.description}</p>
      ) : null}
      <div className="mt-auto flex flex-wrap items-center justify-end gap-3">{actions}</div>
    </Card>
  )
}

export function IngredientCategoryCard({
  category,
  actions,
}: {
  category: IngredientCategory
  actions?: ReactNode
}) {
  return (
    <Card as="article" variant="interactive" className="flex h-full flex-col gap-3 p-5">
      <div className="flex items-start justify-between gap-3">
        <h2 className="m-0 text-base font-semibold break-words">{category.name}</h2>
        <CatalogStatusBadge status={category.status} />
      </div>
      <p className="m-0 min-h-10 text-sm text-fg-muted">
        {category.description ?? 'Sem descrição.'}
      </p>
      <p className="m-0 text-sm">
        <span className="font-semibold [font-variant-numeric:tabular-nums]">
          {category.activeIngredientCount}
        </span>{' '}
        {category.activeIngredientCount === 1 ? 'ingrediente ativo' : 'ingredientes ativos'}
      </p>
      {actions}
    </Card>
  )
}

export type ViewMode = 'table' | 'cards'

export const INGREDIENT_SORT_OPTIONS: Array<[IngredientSort, string]> = [
  ['name,asc', 'Nome (A–Z)'],
  ['name,desc', 'Nome (Z–A)'],
  ['code,asc', 'Código'],
  ['updatedAt,desc', 'Atualização recente'],
]

/**
 * Filtros de ingredientes. A dimensão restringe as unidades oferecidas: com "Massa", só
 * mg, g e kg aparecem; sem dimensão, as unidades vêm agrupadas por dimensão.
 */
export function IngredientToolbar({
  search,
  onSearch,
  categories,
  categoryId,
  onCategory,
  dimension,
  onDimension,
  baseUnit,
  onBaseUnit,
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
  categories: IngredientCategory[]
  categoryId: string
  onCategory: (value: string) => void
  dimension: MeasurementDimension | ''
  onDimension: (value: MeasurementDimension | '') => void
  baseUnit: MeasurementUnit | ''
  onBaseUnit: (value: MeasurementUnit | '') => void
  status: StatusFilter
  onStatus: (value: StatusFilter) => void
  sort: IngredientSort
  onSort: (value: IngredientSort) => void
  view: ViewMode
  onView: (value: ViewMode) => void
  onClear: () => void
  dirty: boolean
}) {
  return (
    <FilterBar label="Filtros de ingredientes">
      <div className="grid w-full gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-[minmax(14rem,1.6fr)_repeat(5,minmax(8rem,1fr))]">
        <SearchInput
          label="Buscar por nome ou código"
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
          label="Dimensão"
          value={dimension}
          onChange={(event) => {
            const value = event.target.value
            onDimension(isDimension(value) ? value : '')
          }}
        >
          <option value="">Todas</option>
          {DIMENSIONS.map((item) => (
            <option key={item.value} value={item.value}>
              {item.label}
            </option>
          ))}
        </Select>
        <Select
          label="Unidade base"
          value={baseUnit}
          onChange={(event) => {
            const value = event.target.value
            onBaseUnit(isUnit(value) ? value : '')
          }}
        >
          <option value="">Todas</option>
          {dimension
            ? unitsOf(dimension).map((unit) => (
                <option key={unit} value={unit}>
                  {unitLabel(unit)}
                </option>
              ))
            : DIMENSIONS.map((item) => (
                <optgroup key={item.value} label={item.label}>
                  {unitsOf(item.value).map((unit) => (
                    <option key={unit} value={unit}>
                      {unitLabel(unit)}
                    </option>
                  ))}
                </optgroup>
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
          onChange={(event) => onSort(event.target.value as IngredientSort)}
        >
          {INGREDIENT_SORT_OPTIONS.map(([value, label]) => (
            <option key={value} value={value}>
              {label}
            </option>
          ))}
        </Select>
        <div className="flex flex-wrap items-center gap-2 sm:col-span-2 lg:col-span-3 xl:col-span-6">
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

/** Estado de erro de ingredientes. Revogação e sessão expirada não mantêm dados anteriores. */
export function IngredientError({
  failure,
  onRetry,
}: {
  failure: ManagementFailure
  onRetry: () => void
}) {
  if (failure.kind === 'expired') {
    return (
      <div className="flex flex-col items-center gap-3 py-8 text-center" role="alert">
        <p className="m-0 font-semibold">Sessão expirada</p>
        <p className="m-0 text-sm text-fg-muted">{ingredientFailureMessage(failure)}</p>
        <Link
          className="brasea-halo-focus rounded-full text-sm font-medium text-primary"
          to="/login"
        >
          Entrar de novo
        </Link>
      </div>
    )
  }
  return (
    <ErrorState
      title={
        failure.kind === 'denied'
          ? 'Acesso aos ingredientes indisponível'
          : 'Ingredientes indisponíveis'
      }
      description={ingredientFailureMessage(failure)}
      onRetry={failure.kind === 'denied' ? undefined : onRetry}
    />
  )
}

export function DimensionBadge({ dimension }: { dimension: MeasurementDimension }) {
  const Icon = DIMENSION_ICON[dimension]
  return (
    <Badge tone="neutral" className="inline-flex items-center gap-1">
      <Icon aria-hidden="true" size={14} strokeWidth={1.75} />
      {dimensionLabel(dimension)}
    </Badge>
  )
}
