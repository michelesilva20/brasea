import AxeBuilder from '@axe-core/playwright'
import { expect, test, type Page } from '@playwright/test'

/**
 * Cenários mínimos da missão ENG-002 (somente interface). Nenhum cenário valida autenticação
 * funcional: não existe backend, sessão ou envio de e-mail.
 */

const LOGIN = '/login'

async function openLogin(page: Page, path = LOGIN) {
  await page.goto(path)
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
}

/** Registra todas as requisições que saem da página. */
function trackRequests(page: Page) {
  const requests: { url: string; method: string; body: string | null }[] = []
  page.on('request', (request) => {
    requests.push({ url: request.url(), method: request.method(), body: request.postData() })
  })
  return requests
}

test.describe('Login', () => {
  test('1. acessa a tela de login (/ redireciona para /login)', async ({ page }) => {
    await page.goto('/')
    await expect(page).toHaveURL(/\/login$/)
    await expect(page.getByRole('heading', { level: 1, name: 'Bom ter você aqui.' })).toBeVisible()
    await expect(page).toHaveTitle(/BRASEA/)
  })

  test('2. renderiza a marca oficial (logo PNG/SVG do kit, sem redesenho)', async ({ page }) => {
    await openLogin(page)
    const logo = page.getByRole('img', { name: 'BRASEA' }).first()
    await expect(logo).toBeVisible()
    const loaded = await logo.evaluate(
      (img: HTMLImageElement) => img.complete && img.naturalWidth > 0,
    )
    expect(loaded).toBe(true)
    await expect(logo).toHaveAttribute('data-logo-variant', 'principal')
    await expect(page.getByText('The Food Service OS')).toHaveCount(0)
    await expect(page.getByRole('img', { name: 'BRASEA' })).toHaveCount(1)
  })

  test('2b. no tema escuro usa o logo negativo oficial', async ({ browser }) => {
    const context = await browser.newContext({ colorScheme: 'dark' })
    const page = await context.newPage()
    await openLogin(page)
    await expect(page.getByRole('img', { name: 'BRASEA' })).toHaveAttribute(
      'data-logo-variant',
      'negativo',
    )
    await context.close()
  })

  test('3. exibe os campos, rótulos e ações', async ({ page }) => {
    await openLogin(page)
    await expect(page.getByLabel('E-mail profissional')).toHaveAttribute(
      'placeholder',
      'voce@empresa.com',
    )
    await expect(page.getByLabel(/^Senha/)).toHaveAttribute('placeholder', 'Sua senha')
    await expect(page.getByRole('link', { name: 'Esqueci minha senha' })).toBeVisible()
    await expect(page.getByRole('button', { name: 'Acessar meu espaço' })).toBeVisible()
    await expect(page.getByText('Seu espaço de trabalho BRASEA.')).toBeVisible()
  })

  test('4. formulário vazio exibe validações sem enviar nada', async ({ page }) => {
    const requests = trackRequests(page)
    await openLogin(page)
    const before = requests.length
    await page.getByRole('button', { name: 'Acessar meu espaço' }).click()
    await expect(page.getByText('Informe seu e-mail')).toBeVisible()
    await expect(page.getByText('Informe sua senha')).toBeVisible()
    await expect(page.getByLabel('E-mail profissional')).toHaveAttribute('aria-invalid', 'true')
    expect(requests.slice(before).filter((r) => r.method !== 'GET')).toHaveLength(0)
  })

  test('5. valida e-mail inválido', async ({ page }) => {
    await openLogin(page)
    await page.getByLabel('E-mail profissional').fill('sem-dominio')
    await page.getByLabel(/^Senha/).fill('x')
    await page.getByRole('button', { name: 'Acessar meu espaço' }).click()
    await expect(page.getByText('Informe um e-mail válido')).toBeVisible()
  })

  test('6. alterna a visibilidade da senha', async ({ page }) => {
    await openLogin(page)
    const password = page.getByLabel(/^Senha/)
    await expect(password).toHaveAttribute('type', 'password')
    await page.getByRole('button', { name: 'Mostrar senha' }).click()
    await expect(password).toHaveAttribute('type', 'text')
    await page.getByRole('button', { name: 'Ocultar senha' }).click()
    await expect(password).toHaveAttribute('type', 'password')
  })

  test('7. alterna o tema claro/escuro', async ({ page }) => {
    await openLogin(page)
    await expect(page.locator('html')).toHaveAttribute('data-theme', 'light')
    await page.getByTestId('theme-toggle').click()
    await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark')
    await page.getByTestId('theme-toggle').click()
    await expect(page.locator('html')).toHaveAttribute('data-theme', 'light')
  })

  test('8. recarrega e mantém o tema (apenas preferência visual no localStorage)', async ({
    page,
  }) => {
    await openLogin(page)
    await page.getByTestId('theme-toggle').click()
    await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark')
    await page.reload()
    await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark')
    const storage = await page.evaluate(() => ({ ...window.localStorage }))
    expect(storage).toEqual({ 'brasea.theme': 'dark' })
  })

  test('8b. o tema é aplicado antes da primeira pintura (sem flash)', async ({ browser }) => {
    const context = await browser.newContext({ colorScheme: 'light' })
    await context.addInitScript(() => window.localStorage.setItem('brasea.theme', 'dark'))
    const page = await context.newPage()
    await page.goto(LOGIN, { waitUntil: 'commit' })
    await page.waitForFunction(() => document.documentElement.dataset['theme'] !== undefined)
    expect(await page.evaluate(() => document.documentElement.dataset['theme'])).toBe('dark')
    await context.close()
  })

  test('11. navegação por teclado: ordem lógica e foco visível', async ({ page }) => {
    await openLogin(page)
    await page.keyboard.press('Tab')
    await expect(page.getByRole('link', { name: 'Ir para o formulário' })).toBeFocused()
    const order = ['Ativar tema escuro', 'E-mail profissional', 'Senha']
    for (const name of order) {
      await page.keyboard.press('Tab')
      const focused = page.locator(':focus')
      const label =
        (await focused.getAttribute('aria-label')) ??
        (await focused.evaluate((el) => (el.textContent ?? '').trim())) ??
        ''
      if (name === 'E-mail profissional' || name === 'Senha') {
        await expect(page.getByLabel(new RegExp('^' + name))).toBeFocused()
      } else {
        expect(label).toContain(name)
      }
    }
    await page.keyboard.press('Tab')
    await expect(page.getByRole('button', { name: 'Mostrar senha' })).toBeFocused()
    await page.keyboard.press('Tab')
    await expect(page.getByRole('link', { name: 'Esqueci minha senha' })).toBeFocused()
    await page.keyboard.press('Tab')
    const submit = page.getByRole('button', { name: 'Acessar meu espaço' })
    await expect(submit).toBeFocused()
    const ring = await submit.evaluate((el) => getComputedStyle(el).boxShadow)
    expect(ring).not.toBe('none')
  })

  test('11b. envio por teclado (Enter) dispara a validação', async ({ page }) => {
    await openLogin(page)
    await page.getByLabel('E-mail profissional').focus()
    await page.keyboard.press('Enter')
    await expect(page.getByText('Informe seu e-mail')).toBeVisible()
  })

  test('composição: fotografia à esquerda, formulário à direita e sem controle de pausa', async ({
    browser,
  }) => {
    const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
    const page = await context.newPage()
    await openLogin(page)
    await page.waitForTimeout(1600)
    await expect(page.getByRole('complementary')).toHaveCount(0)
    await expect(page.getByRole('button', { name: /Pausar|Retomar/ })).toHaveCount(0)

    const photo = (await page.getByTestId('gastronomic-image').boundingBox())!
    const petal = (await page.getByTestId('signature-petal').boundingBox())!
    const logo = (await page.getByRole('img', { name: 'BRASEA' }).boundingBox())!
    const form = (await page.getByTestId('login-form').boundingBox())!
    const toggle = (await page.getByTestId('theme-toggle').boundingBox())!

    // Fotografia vertical (3:4) e à esquerda do grupo funcional.
    expect(photo.height).toBeGreaterThan(photo.width)
    expect(photo.width / photo.height).toBeCloseTo(0.75, 1)
    expect(photo.x + photo.width).toBeLessThan(logo.x)
    // Logo acima do formulário, na mesma coluna, com largura entre 170 e 200 px.
    expect(logo.y + logo.height).toBeLessThan(form.y)
    expect(Math.abs(logo.x - form.x)).toBeLessThanOrEqual(2)
    expect(logo.width).toBeGreaterThanOrEqual(170)
    expect(logo.width).toBeLessThanOrEqual(200)
    // Formulário com no máximo 480 px.
    expect(form.width).toBeLessThanOrEqual(480)
    // Pétala sobreposta ao canto inferior direito da fotografia.
    expect(petal.x).toBeLessThan(photo.x + photo.width)
    expect(petal.x + petal.width).toBeGreaterThan(photo.x + photo.width)
    expect(petal.y + petal.height).toBeGreaterThan(photo.y + photo.height)
    expect(petal.y).toBeLessThan(photo.y + photo.height)
    // Controle de tema no canto superior direito, 44 x 44 px.
    expect(toggle.x + toggle.width).toBeGreaterThan(1440 - 80)
    expect(toggle.y).toBeLessThan(60)
    expect(toggle.width).toBeGreaterThanOrEqual(44)
    expect(toggle.height).toBeGreaterThanOrEqual(44)
    await context.close()
  })

  test('fotografia: carrega o asset oficial ou exibe placeholder identificado', async ({
    page,
  }) => {
    await openLogin(page)
    const photo = page.getByTestId('gastronomic-image')
    const state = await photo.getAttribute('data-photo-state')
    if (state === 'image') {
      const img = photo.locator('img')
      await expect
        .poll(() => img.evaluate((el: HTMLImageElement) => el.complete && el.naturalWidth > 0))
        .toBe(true)
      await expect(img).toHaveAttribute('fetchpriority', 'high')
    } else {
      // Asset oficial ausente: o placeholder é identificado como pendência.
      expect(state).toBe('placeholder')
      await expect(photo).toContainText('Fotografia editorial pendente')
    }
  })

  test('microinteração: a seta do botão desloca no máximo 3 px no hover', async ({ page }) => {
    await openLogin(page)
    await page.waitForTimeout(1600)
    const button = page.getByRole('button', { name: 'Acessar meu espaço' })
    const arrow = button.locator('span[aria-hidden="true"]').last()
    const before = await arrow.evaluate((el) => parseFloat(getComputedStyle(el).translate) || 0)
    await button.hover()
    await page.waitForTimeout(400)
    const after = await arrow.evaluate((el) => parseFloat(getComputedStyle(el).translate) || 0)
    expect(after - before).toBeGreaterThan(0)
    expect(after - before).toBeLessThanOrEqual(3.01)
  })

  test('microinteração: o rótulo flutua, o foco usa halo e o link desenha o sublinhado', async ({
    page,
  }) => {
    await openLogin(page)
    await page.waitForTimeout(1600)
    const email = page.getByLabel('E-mail profissional')
    const label = page
      .locator('label.brasea-float-label')
      .filter({ hasText: 'E-mail profissional' })
    const field = email.locator('xpath=ancestor::div[contains(@class,"brasea-field")][1]')
    const sizeBefore = await label.evaluate((el) => parseFloat(getComputedStyle(el).fontSize))
    await email.focus()
    await page.waitForTimeout(250)
    const sizeAfter = await label.evaluate((el) => parseFloat(getComputedStyle(el).fontSize))
    expect(sizeAfter).toBeLessThan(sizeBefore)
    const halo = await field.evaluate((el) => getComputedStyle(el).boxShadow)
    expect(halo).not.toBe('none')
    const primary = await page.evaluate(() => {
      const probe = document.createElement('span')
      probe.style.color = 'var(--brasea-color-primary)'
      document.body.append(probe)
      const color = getComputedStyle(probe).color
      probe.remove()
      return color
    })
    await expect.poll(() => label.evaluate((el) => getComputedStyle(el).color)).toBe(primary)
    const link = page.getByRole('link', { name: 'Esqueci minha senha' })
    const draw = link.locator('.brasea-link-draw')
    const underlineBefore = await draw.evaluate((el) => getComputedStyle(el).backgroundSize)
    await link.hover()
    await page.waitForTimeout(250)
    const underlineAfter = await draw.evaluate((el) => getComputedStyle(el).backgroundSize)
    expect(underlineAfter).not.toBe(underlineBefore)
  })

  test('sem animações infinitas (a coreografia termina e não há movimento contínuo)', async ({
    page,
  }) => {
    await openLogin(page)
    await page.waitForTimeout(1800)
    const infinite = await page.evaluate(
      () =>
        document.getAnimations().filter((a) => (a.effect?.getTiming().iterations ?? 1) === Infinity)
          .length,
    )
    expect(infinite).toBe(0)
  })

  test('preserva a composição ao navegar entre login e recuperação', async ({ page }) => {
    await openLogin(page)
    await page.waitForTimeout(1600)
    const before = await page.getByTestId('gastronomic-image').boundingBox()
    await page.getByRole('link', { name: 'Esqueci minha senha' }).click()
    await expect(
      page.getByRole('heading', { level: 1, name: 'Recupere seu acesso.' }),
    ).toBeVisible()
    await page.waitForTimeout(600)
    const after = await page.getByTestId('gastronomic-image').boundingBox()
    for (const key of ['x', 'y', 'width', 'height'] as const) {
      expect(after![key]).toBeCloseTo(before![key], 0)
    }
  })
})
test.describe('Recuperação de acesso', () => {
  test('9 e 10. navega para a recuperação e retorna ao login', async ({ page }) => {
    await openLogin(page)
    await page.getByRole('link', { name: 'Esqueci minha senha' }).click()
    await expect(page).toHaveURL(/\/forgot-password$/)
    await expect(
      page.getByRole('heading', { level: 1, name: 'Recupere seu acesso.' }),
    ).toBeVisible()
    await expect(page.getByText('Informe o e-mail vinculado à sua conta BRASEA.')).toBeVisible()
    await page.getByRole('link', { name: 'Voltar ao login' }).click()
    await expect(page).toHaveURL(/\/login$/)
    await expect(page.getByRole('heading', { level: 1, name: 'Bom ter você aqui.' })).toBeVisible()
  })

  test('valida e informa indisponibilidade sem simular envio', async ({ page }) => {
    const requests = trackRequests(page)
    await openLogin(page, '/forgot-password')
    const before = requests.length
    await page.getByRole('button', { name: 'Recuperar acesso' }).click()
    await expect(page.getByText('Informe seu e-mail')).toBeVisible()
    await page.getByLabel('E-mail profissional').fill('voce@empresa.com')
    await page.getByRole('button', { name: 'Recuperar acesso' }).click()
    await expect(page.getByText('Recuperação indisponível no momento')).toBeVisible()
    await expect(page.getByText(/Nenhum e-mail foi enviado/)).toBeVisible()
    expect(requests.slice(before).filter((r) => r.method !== 'GET')).toHaveLength(0)
  })
})

test.describe('Rotas', () => {
  test('rota inexistente mostra 404 simples', async ({ page }) => {
    await page.goto('/nao-existe')
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
    await expect(page.getByTestId('login-form')).toHaveCount(0)
  })
})

test.describe('Responsividade (12 e 13)', () => {
  const viewports = [
    [1920, 1080],
    [1440, 900],
    [1366, 768],
    [1024, 768],
    [768, 1024],
    [430, 932],
    [390, 844],
    [375, 667],
    [320, 640],
  ] as const

  for (const path of ['/login', '/forgot-password']) {
    for (const [width, height] of viewports) {
      test(`${path} em ${width}x${height} sem rolagem horizontal`, async ({ browser }) => {
        const context = await browser.newContext({ viewport: { width, height } })
        const page = await context.newPage()
        await openLogin(page, path)
        await page.waitForTimeout(1600)
        const overflow = await page.evaluate(() => ({
          doc: document.documentElement.scrollWidth - document.documentElement.clientWidth,
          body: document.body.scrollWidth - document.documentElement.clientWidth,
        }))
        expect(overflow.doc).toBeLessThanOrEqual(0)
        expect(overflow.body).toBeLessThanOrEqual(0)
        const submit = page.getByRole('button', { name: /Acessar meu espaço|Recuperar acesso/ })
        await expect(submit).toBeVisible()
        const box = await submit.boundingBox()
        expect(box?.height ?? 0).toBeGreaterThanOrEqual(44)
        await context.close()
      })
    }
  }
})

test.describe('Movimento reduzido (14)', () => {
  test('desativa animações contínuas e a coreografia de entrada', async ({ browser }) => {
    const context = await browser.newContext({ reducedMotion: 'reduce' })
    const page = await context.newPage()
    await openLogin(page)
    // Sem coreografia: fotografia, pétala e logo já estão visíveis e sem deslocamento/escala.
    for (const id of ['gastronomic-image', 'signature-petal']) {
      const style = await page.getByTestId(id).evaluate((el) => {
        const node = el.closest('[style]') as HTMLElement | null
        return { opacity: getComputedStyle(el).opacity, transform: node?.style.transform ?? '' }
      })
      expect(Number(style.opacity)).toBe(1)
      expect(style.transform === '' || style.transform === 'none').toBe(true)
    }
    // O conteúdo funcional fica visível imediatamente.
    await expect(page.getByLabel('E-mail profissional')).toBeVisible()
    const opacity = await page
      .getByRole('button', { name: 'Acessar meu espaço' })
      .evaluate((el) => getComputedStyle(el.parentElement as HTMLElement).opacity)
    expect(Number(opacity)).toBe(1)
    await context.close()
  })
})

test.describe('Privacidade das credenciais (15)', () => {
  test('nenhuma credencial é enviada, persistida ou registrada', async ({ page }) => {
    const requests = trackRequests(page)
    const consoleMessages: string[] = []
    page.on('console', (message) => consoleMessages.push(message.text()))
    await openLogin(page)

    const email = 'teste.sintetico@example.com'
    const secret = 'SenhaSintetica#123'
    await page.getByLabel('E-mail profissional').fill(email)
    await page.getByLabel(/^Senha/).fill(secret)
    await page.getByRole('button', { name: 'Acessar meu espaço' }).click()
    await expect(page.getByText('Integração de acesso em preparação')).toBeVisible()
    await page.waitForTimeout(500)

    const origin = new URL(page.url()).origin
    const external = requests.filter((r) => !r.url.startsWith(origin) && !r.url.startsWith('data:'))
    expect(external, 'requisições para origens externas').toEqual([])

    const writes = requests.filter((r) => r.method !== 'GET' && r.method !== 'HEAD')
    expect(writes, 'requisições com corpo').toEqual([])
    for (const r of requests) {
      expect(r.url).not.toContain(secret)
      expect(r.url).not.toContain(encodeURIComponent(email))
      expect(r.body ?? '').not.toContain(secret)
    }

    expect(page.url()).not.toContain(secret)
    expect(page.url()).not.toContain('email=')
    const stored = await page.evaluate(() =>
      JSON.stringify({ local: { ...localStorage }, session: { ...sessionStorage } }),
    )
    expect(stored).not.toContain(secret)
    expect(stored).not.toContain(email)
    expect(await page.evaluate(() => document.cookie)).toBe('')
    expect(consoleMessages.join('\n')).not.toContain(secret)
    await expect(page.getByLabel(/^Senha/)).toHaveValue('')
  })
})

test.describe('Acessibilidade automatizada (axe-core)', () => {
  // Verificação automatizada parcial: não comprova conformidade WCAG completa.
  for (const scheme of ['light', 'dark'] as const) {
    for (const path of ['/login', '/forgot-password']) {
      test(`${path} (${scheme}) sem violações WCAG 2.x A/AA detectáveis`, async ({ browser }) => {
        const context = await browser.newContext({ colorScheme: scheme })
        const page = await context.newPage()
        await openLogin(page, path)
        await page.waitForTimeout(1800)
        const results = await new AxeBuilder({ page })
          .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'])
          .analyze()
        expect(
          results.violations.map((v) => ({
            id: v.id,
            impact: v.impact,
            nodes: v.nodes.map((n) => n.target.join(' ')),
          })),
        ).toEqual([])
        await context.close()
      })
    }
  }

  test('estado de erro de validação sem violações (light)', async ({ page }) => {
    await openLogin(page)
    await page.getByRole('button', { name: 'Acessar meu espaço' }).click()
    await expect(page.getByText('Informe seu e-mail')).toBeVisible()
    await page.waitForTimeout(1800)
    const results = await new AxeBuilder({ page })
      .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'])
      .analyze()
    expect(results.violations.map((v) => v.id)).toEqual([])
  })
})
