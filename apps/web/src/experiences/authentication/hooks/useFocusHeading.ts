import { useEffect, useRef } from 'react'
import { useLocation } from 'react-router'

/**
 * Move o foco para o título quando a tela é aberta por navegação (não na carga inicial), para
 * que usuários de teclado e leitores de tela percebam a nova tela. A entrada inicial do
 * histórico usa a chave `default`.
 */
export function useFocusHeading<T extends HTMLElement>() {
  const ref = useRef<T>(null)
  const { key } = useLocation()

  useEffect(() => {
    if (key === 'default') return
    ref.current?.focus({ preventScroll: true })
  }, [key])

  return ref
}
