import { useState } from 'react'
import type { Meta, StoryObj } from '@storybook/react-vite'
import { Button } from './Button.tsx'
import { ConfirmDialog } from './ConfirmDialog.tsx'
import { Drawer } from './Drawer.tsx'
import { Modal } from './Modal.tsx'

const meta = { title: 'Overlays/Modal', component: Modal } satisfies Meta<typeof Modal>
export default meta
type Story = StoryObj

function Demo() {
  const [modal, setModal] = useState(false)
  const [confirm, setConfirm] = useState(false)
  const [drawer, setDrawer] = useState(false)
  return (
    <div className="flex flex-wrap gap-3">
      <Button onClick={() => setModal(true)}>Modal</Button>
      <Button variant="destructive" onClick={() => setConfirm(true)}>
        Confirmar exclusão
      </Button>
      <Button variant="outline" onClick={() => setDrawer(true)}>
        Painel
      </Button>
      <Modal
        open={modal}
        onClose={() => setModal(false)}
        title="Novo produto"
        description="Diálogo de exemplo. Nada é gravado."
        footer={<Button onClick={() => setModal(false)}>Fechar</Button>}
      >
        <p className="m-0 text-sm">Conteúdo centralizado na viewport.</p>
      </Modal>
      <ConfirmDialog
        open={confirm}
        destructive
        title="Excluir produto"
        description="Esta ação de exemplo não remove nenhum dado."
        confirmLabel="Excluir"
        onConfirm={() => setConfirm(false)}
        onClose={() => setConfirm(false)}
      />
      <Drawer open={drawer} onClose={() => setDrawer(false)} title="Filtros">
        <p className="m-0 text-sm">Painel lateral reutilizável.</p>
      </Drawer>
    </div>
  )
}

export const Centralizado: Story = { render: () => <Demo /> }
