import type { Meta, StoryObj } from '@storybook/react-vite'
import { useState } from 'react'
import { MemoryRouter } from 'react-router'
import type { StatusFilter } from '../api.ts'
import { ManagementNav } from '../components/ManagementNav.tsx'
import type { Ingredient, IngredientCategory, IngredientSort } from './ingredients-api.ts'
import {
  DimensionBadge,
  DimensionMark,
  IngredientActions,
  IngredientCard,
  IngredientCategoryCard,
  IngredientToolbar,
  type ViewMode,
} from './components/IngredientParts.tsx'
import {
  keepCompatibleUnit,
  type MeasurementDimension,
  type MeasurementUnit,
} from './measurement.ts'

/** Fixtures explicitamente demonstrativas. A área autenticada usa somente a API real. */
const demoCategory: IngredientCategory = {
  id: 'demo-ingredient-category',
  organizationId: 'demo-organization',
  name: 'Secos (demonstração)',
  description: 'Exemplo do Storybook, sem dado operacional.',
  status: 'ACTIVE',
  activeIngredientCount: 3,
  createdAt: '2026-12-03T10:00:00Z',
  updatedAt: '2026-12-03T10:00:00Z',
  version: 0,
}

const demoIngredient: Ingredient = {
  id: 'demo-ingredient',
  organizationId: 'demo-organization',
  categoryId: demoCategory.id,
  categoryName: demoCategory.name,
  name: 'Ingrediente de demonstração',
  description: 'Sem estoque, custo ou fornecedor: só cadastro e unidade base.',
  code: 'DEMO-01',
  measurementDimension: 'MASS',
  baseUnit: 'KG',
  status: 'ACTIVE',
  createdAt: '2026-12-03T10:00:00Z',
  updatedAt: '2026-12-03T10:00:00Z',
  version: 0,
}

const noop = () => undefined

const meta = {
  title: 'Plataforma/Management/Ingredientes',
  decorators: [
    (Story) => (
      <MemoryRouter initialEntries={['/app/management/ingredients']}>
        <div className="ws-canvas max-w-5xl p-6 text-fg">
          <Story />
        </div>
      </MemoryRouter>
    ),
  ],
} satisfies Meta

export default meta
type Story = StoryObj<typeof meta>

export const Card: Story = {
  render: () => (
    <div className="grid max-w-sm gap-4">
      <IngredientCard
        ingredient={demoIngredient}
        actions={
          <IngredientActions
            ingredient={demoIngredient}
            canManage
            onEdit={noop}
            onArchive={noop}
            onReactivate={noop}
          />
        }
      />
    </div>
  ),
}

export const ArchivedWithoutCategory: Story = {
  render: () => {
    const archived: Ingredient = {
      ...demoIngredient,
      status: 'ARCHIVED',
      categoryId: null,
      categoryName: null,
      code: null,
      measurementDimension: 'COUNT',
      baseUnit: 'UNIT',
    }
    return (
      <div className="grid max-w-sm gap-4">
        <IngredientCard
          ingredient={archived}
          actions={
            <IngredientActions
              ingredient={archived}
              canManage
              onEdit={noop}
              onArchive={noop}
              onReactivate={noop}
            />
          }
        />
      </div>
    )
  },
}

export const Dimensions: Story = {
  render: () => (
    <div className="flex flex-wrap items-center gap-4">
      {(['MASS', 'VOLUME', 'COUNT'] as const).map((dimension) => (
        <div key={dimension} className="flex items-center gap-2">
          <DimensionMark dimension={dimension} />
          <DimensionBadge dimension={dimension} />
        </div>
      ))}
    </div>
  ),
}

export const Categories: Story = {
  render: () => (
    <div className="grid max-w-sm gap-4">
      <IngredientCategoryCard category={demoCategory} />
      <IngredientCategoryCard
        category={{ ...demoCategory, status: 'ARCHIVED', activeIngredientCount: 0 }}
      />
    </div>
  ),
}

function ToolbarDemo() {
  const [search, setSearch] = useState('')
  const [categoryId, setCategoryId] = useState('')
  const [dimension, setDimension] = useState<MeasurementDimension | ''>('')
  const [baseUnit, setBaseUnit] = useState<MeasurementUnit | ''>('')
  const [status, setStatus] = useState<StatusFilter>('ACTIVE')
  const [sort, setSort] = useState<IngredientSort>('name,asc')
  const [view, setView] = useState<ViewMode>('table')
  return (
    <div className="grid gap-4">
      <ManagementNav />
      <IngredientToolbar
        search={search}
        onSearch={setSearch}
        categories={[demoCategory]}
        categoryId={categoryId}
        onCategory={setCategoryId}
        dimension={dimension}
        onDimension={(value) => {
          setDimension(value)
          setBaseUnit((current) => keepCompatibleUnit(value, current))
        }}
        baseUnit={baseUnit}
        onBaseUnit={setBaseUnit}
        status={status}
        onStatus={setStatus}
        sort={sort}
        onSort={setSort}
        view={view}
        onView={setView}
        onClear={() => {
          setSearch('')
          setCategoryId('')
          setDimension('')
          setBaseUnit('')
          setStatus('ACTIVE')
          setSort('name,asc')
        }}
        dirty={Boolean(
          search ||
          categoryId ||
          dimension ||
          baseUnit ||
          status !== 'ACTIVE' ||
          sort !== 'name,asc',
        )}
      />
    </div>
  )
}

export const Toolbar: Story = { render: () => <ToolbarDemo /> }
