import { useEffect } from 'react'

/** Atualiza o título do documento para cada tela da experiência. */
export function usePageTitle(title: string) {
  useEffect(() => {
    document.title = `${title} · BRASEA`
  }, [title])
}
