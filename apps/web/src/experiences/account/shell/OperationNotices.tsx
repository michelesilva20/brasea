import { useState } from 'react'
import { Bell } from 'lucide-react'
import { Drawer, IconButton } from '@brasea/ui'
import { useMediaQuery } from '../../../shared/hooks/useMediaQuery.ts'
import { AnchoredPanel } from '../../workspace/components/AnchoredPanel.tsx'

/**
 * Avisos da área autenticada. Ainda não existe serviço de avisos: o painel diz isso em vez de
 * mostrar exemplos. Nenhum dado de demonstração entra na sessão real.
 */
export function OperationNotices() {
  const compact = useMediaQuery('(max-width: 767px)')
  const [open, setOpen] = useState(false)
  const close = () => setOpen(false)
  const trigger = (
    <IconButton
      label="Avisos"
      variant="subtle"
      aria-expanded={open}
      aria-haspopup="dialog"
      icon={<Bell size={20} strokeWidth={1.75} />}
      onClick={() => setOpen((value) => !value)}
    />
  )
  const body = (
    <p role="status" className="m-0 text-sm text-fg-muted">
      Nenhum aviso por enquanto. Os avisos da operação aparecem aqui quando os módulos que os geram
      estiverem ativos.
    </p>
  )
  if (compact) {
    return (
      <>
        {trigger}
        <Drawer open={open} onClose={close} title="Avisos">
          {body}
        </Drawer>
      </>
    )
  }
  return (
    <AnchoredPanel label="Avisos" open={open} onClose={close} trigger={trigger}>
      {body}
    </AnchoredPanel>
  )
}
