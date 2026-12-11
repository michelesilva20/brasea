import { useState } from 'react'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { RecipeEditor, type RecipeEditorValue } from './RecipeEditor.tsx'

const ingredients = [
  {
    id: 'a',
    label: 'Farinha',
    units: [
      { value: 'G', label: 'g' },
      { value: 'KG', label: 'kg' },
    ],
  },
  { id: 'b', label: 'Ovo', units: [{ value: 'UNIT', label: 'un' }] },
  { id: 'z', label: 'Sal antigo', units: [{ value: 'G', label: 'g' }], archived: true },
]
const yieldUnits = [{ value: 'PORTION', label: 'porções' }]
const base: RecipeEditorValue = {
  yieldQuantity: '',
  yieldUnit: '',
  items: [],
  steps: [
    { key: 's1', text: 'Primeiro' },
    { key: 's2', text: 'Segundo' },
  ],
  notes: '',
}

function Harness({
  initial = base,
  onValue,
}: {
  initial?: RecipeEditorValue
  onValue?: (v: RecipeEditorValue) => void
}) {
  const [value, setValue] = useState(initial)
  let key = 0
  return (
    <RecipeEditor
      value={value}
      onChange={(next) => {
        setValue(next)
        onValue?.(next)
      }}
      ingredients={ingredients}
      yieldUnits={yieldUnits}
      newKey={() => `k${key++}`}
    />
  )
}

describe('RecipeEditor', () => {
  it('adiciona um item, oferece só ingredientes ativos e só as unidades da dimensão', async () => {
    const user = userEvent.setup()
    let last: RecipeEditorValue = base
    render(<Harness onValue={(v) => (last = v)} />)
    await user.click(screen.getByRole('button', { name: 'Adicionar ingrediente' }))
    const select = screen.getByLabelText('Ingrediente 1')
    expect(screen.queryByRole('option', { name: /Sal antigo/ })).toBeNull()
    await user.selectOptions(select, 'b')
    const unit = screen.getByLabelText('Unidade 1')
    expect(Array.from((unit as HTMLSelectElement).options).map((o) => o.value)).toEqual(['UNIT'])
    await user.type(screen.getByLabelText('Quantidade 1'), '2,5')
    expect(last.items[0]).toMatchObject({ ingredientId: 'b', unit: 'UNIT', quantity: '2,5' })
  })

  it('reordena passos com Alt + seta e com os botões', async () => {
    const user = userEvent.setup()
    let last: RecipeEditorValue = base
    render(<Harness onValue={(v) => (last = v)} />)
    screen.getByLabelText('Passo 2').focus()
    await user.keyboard('{Alt>}{ArrowUp}{/Alt}')
    expect(last.steps.map((s) => s.text)).toEqual(['Segundo', 'Primeiro'])
    await user.click(screen.getByRole('button', { name: 'Mover passo 1 para baixo' }))
    expect(last.steps.map((s) => s.text)).toEqual(['Primeiro', 'Segundo'])
  })

  it('em somente leitura não mostra controles de escrita', () => {
    render(
      <RecipeEditor
        value={{ ...base, items: [{ key: 'i', ingredientId: 'z', quantity: '3', unit: 'G' }] }}
        onChange={() => undefined}
        ingredients={ingredients}
        yieldUnits={yieldUnits}
        newKey={() => 'x'}
        readOnly
      />,
    )
    expect(screen.queryByRole('button')).toBeNull()
    expect(screen.queryByRole('textbox')).toBeNull()
    expect(screen.getByText('(arquivado)')).toBeInTheDocument()
    expect(screen.getByText('3 g')).toBeInTheDocument()
  })
})
