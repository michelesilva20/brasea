import type { Locator, Page } from '@playwright/test'

/**
 * Espera a interface assentar antes de capturar evidência ou medir contraste: fontes
 * carregadas e animações finitas concluídas (entrada de linhas, cards e modais). Animações
 * infinitas, como indicadores de carregamento, não são aguardadas porque nunca terminam.
 * Sem isso, a captura pode registrar um quadro intermediário (ENG-014, Creative QA).
 */
export async function settle(page: Page) {
  await page.evaluate(async () => {
    await document.fonts.ready
    const finite = () =>
      document
        .getAnimations()
        .filter((animation) => (animation.effect?.getTiming().iterations ?? 1) !== Infinity)
    await Promise.allSettled(finite().map((animation) => animation.finished))
    // Uma segunda passada cobre animações iniciadas pela primeira (por exemplo, atraso escalonado).
    await new Promise((resolve) => requestAnimationFrame(() => requestAnimationFrame(resolve)))
    await Promise.allSettled(finite().map((animation) => animation.finished))
  })
}

/** Captura de página ou elemento somente depois de `settle`. */
export async function capture(
  page: Page,
  file: string,
  options: { fullPage?: boolean; target?: Locator } = {},
) {
  await settle(page)
  if (options.target) {
    await options.target.screenshot({ path: file })
    return
  }
  await page.screenshot({ path: file, fullPage: options.fullPage ?? true })
}
