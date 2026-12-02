import { useCallback, useEffect, useRef } from 'react'

/**
 * Atraso demonstrativo para o estado de processamento. Não representa nenhuma operação real:
 * nenhum dado é enviado. O temporizador é cancelado ao desmontar.
 */
export function useDemoDelay(durationMs = 700) {
  const timer = useRef<number | undefined>(undefined)

  useEffect(() => () => window.clearTimeout(timer.current), [])

  return useCallback(
    () =>
      new Promise<void>((resolve) => {
        window.clearTimeout(timer.current)
        timer.current = window.setTimeout(resolve, durationMs)
      }),
    [durationMs],
  )
}
