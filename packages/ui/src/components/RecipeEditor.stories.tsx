import { useState } from 'react'
import type { Meta, StoryObj } from '@storybook/react-vite'
import { RecipeEditor, type RecipeEditorValue } from './RecipeEditor.tsx'

const meta = { title: 'Operational/Recipe Editor', component: RecipeEditor } satisfies Meta<
  typeof RecipeEditor
>
export default meta
type Story = StoryObj

const mass = [
  { value: 'MG', label: 'mg' },
  { value: 'G', label: 'g' },
  { value: 'KG', label: 'kg' },
]
const ingredients = [
  { id: 'a', label: 'Farinha de trigo', units: mass },
  {
    id: 'b',
    label: 'Água',
    units: [
      { value: 'ML', label: 'mL' },
      { value: 'L', label: 'L' },
    ],
  },
  { id: 'c', label: 'Ovo', units: [{ value: 'UNIT', label: 'un' }] },
]
const yieldUnits = [
  { value: 'PORTION', label: 'porções' },
  { value: 'G', label: 'g' },
  { value: 'KG', label: 'kg' },
]
const sample: RecipeEditorValue = {
  yieldQuantity: '8',
  yieldUnit: 'PORTION',
  items: [
    { key: '1', ingredientId: 'a', quantity: '1,5', unit: 'KG' },
    { key: '2', ingredientId: 'b', quantity: '600', unit: 'ML' },
  ],
  steps: [
    { key: 's1', text: 'Misture a farinha e a água.' },
    { key: 's2', text: 'Descanse por uma hora.' },
  ],
  notes: '',
}

let counter = 100
const newKey = () => String(counter++)

function Editable() {
  const [value, setValue] = useState(sample)
  return (
    <RecipeEditor
      value={value}
      onChange={setValue}
      ingredients={ingredients}
      yieldUnits={yieldUnits}
      newKey={newKey}
    />
  )
}

/** Exemplo estático de composição; nenhum dado real. */
export const Edicao: Story = { render: () => <Editable /> }

export const SomenteLeitura: Story = {
  render: () => (
    <RecipeEditor
      value={sample}
      onChange={() => undefined}
      ingredients={ingredients}
      yieldUnits={yieldUnits}
      newKey={newKey}
      readOnly
    />
  ),
}
