import type { Meta, StoryObj } from '@storybook/react-vite'
import { useState } from 'react'
import { MemoryRouter } from 'react-router'
import type { Category, Product, ProductSort, StatusFilter } from './catalog-api.ts'
import {
  CatalogStatusBadge,
  CatalogToolbar,
  CategoryCard,
  ManagementNav,
  ProductActions,
  ProductArtwork,
  ProductCard,
  ProductPrice,
  type ViewMode,
} from './components/CatalogParts.tsx'

/** Fixtures explicitamente demonstrativas. A área autenticada usa somente a API real. */
const demoCategory: Category = {
  id: 'demo-category',
  organizationId: 'demo-organization',
  name: 'Grelhados (demonstração)',
  description: 'Exemplo do Storybook, sem dado operacional.',
  status: 'ACTIVE',
  activeProductCount: 2,
  createdAt: '2026-12-01T10:00:00Z',
  updatedAt: '2026-12-01T10:00:00Z',
  version: 0,
}

const demoProduct: Product = {
  id: 'demo-product',
  organizationId: 'demo-organization',
  categoryId: demoCategory.id,
  categoryName: demoCategory.name,
  name: 'Produto de demonstração',
  description: null,
  sku: 'DEMO-001',
  basePrice: { amount: '42.90', currency: 'BRL' },
  status: 'ACTIVE',
  createdAt: '2026-12-01T10:00:00Z',
  updatedAt: '2026-12-01T10:00:00Z',
  version: 0,
}

const noop = () => undefined

const meta = {
  title: 'Plataforma/Management/Catálogo',
  decorators: [
    (Story) => (
      <MemoryRouter initialEntries={['/app/management/products']}>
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
      <ProductCard
        product={demoProduct}
        actions={
          <ProductActions
            product={demoProduct}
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

export const ArchivedCard: Story = {
  render: () => (
    <div className="grid max-w-sm gap-4">
      <ProductCard
        product={{ ...demoProduct, status: 'ARCHIVED' }}
        actions={
          <ProductActions
            product={{ ...demoProduct, status: 'ARCHIVED' }}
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

export const StatusAndPrice: Story = {
  render: () => (
    <div className="flex flex-wrap items-center gap-4">
      <CatalogStatusBadge status="ACTIVE" />
      <CatalogStatusBadge status="ARCHIVED" />
      <ProductPrice amount="42.90" currency="BRL" />
      <ProductPrice amount="999999.99" currency="BRL" />
    </div>
  ),
}

export const Artwork: Story = {
  render: () => (
    <div className="grid max-w-lg grid-cols-2 gap-4">
      <ProductArtwork name="Produto de demonstração" />
      <ProductArtwork name="Produto arquivado" archived />
    </div>
  ),
}

export const Categories: Story = {
  render: () => (
    <div className="grid max-w-sm gap-4">
      <CategoryCard category={demoCategory} />
      <CategoryCard category={{ ...demoCategory, status: 'ARCHIVED', activeProductCount: 0 }} />
    </div>
  ),
}

function ToolbarDemo() {
  const [search, setSearch] = useState('')
  const [categoryId, setCategoryId] = useState('')
  const [status, setStatus] = useState<StatusFilter>('ACTIVE')
  const [sort, setSort] = useState<ProductSort>('name,asc')
  const [view, setView] = useState<ViewMode>('table')
  return (
    <div className="grid gap-4">
      <ManagementNav />
      <CatalogToolbar
        search={search}
        onSearch={setSearch}
        categories={[demoCategory]}
        categoryId={categoryId}
        onCategory={setCategoryId}
        status={status}
        onStatus={setStatus}
        sort={sort}
        onSort={setSort}
        view={view}
        onView={setView}
        onClear={() => {
          setSearch('')
          setCategoryId('')
          setStatus('ACTIVE')
          setSort('name,asc')
        }}
        dirty={Boolean(search || categoryId || status !== 'ACTIVE' || sort !== 'name,asc')}
      />
    </div>
  )
}

export const Toolbar: Story = { render: () => <ToolbarDemo /> }
