import { render, screen } from '@testing-library/react'
import { Alert, type AlertVariant } from './Alert.tsx'
import { Logo, selectLogoVariant } from './Logo.tsx'
import { Spinner } from './Spinner.tsx'
import { ThemeProvider } from '../theme/ThemeProvider.tsx'

describe('Alert', () => {
  it.each([
    ['info', 'status', 'Informação'],
    ['success', 'status', 'Sucesso'],
    ['warning', 'status', 'Atenção'],
    ['error', 'alert', 'Erro'],
  ] as [AlertVariant, string, string][])(
    '%s usa role=%s e nomeia o tipo para leitores de tela (%s)',
    (variant, role, name) => {
      render(
        <Alert variant={variant} title="Título">
          Mensagem
        </Alert>,
      )
      const alert = screen.getByRole(role)
      expect(alert).toHaveAttribute('data-variant', variant)
      expect(alert).toHaveTextContent(name)
      expect(alert).toHaveTextContent('Título')
      expect(alert).toHaveTextContent('Mensagem')
    },
  )
})

describe('Spinner', () => {
  it('é oculto de tecnologias assistivas', () => {
    const { container } = render(<Spinner />)
    expect(container.firstElementChild).toHaveAttribute('aria-hidden', 'true')
  })
})

describe('Logo', () => {
  it.each([
    ['editorial', 'light', 'monoClaro'],
    ['editorial', 'dark', 'negativo'],
    ['canvas', 'light', 'principal'],
    ['canvas', 'dark', 'negativo'],
  ] as const)('seleciona a variante oficial (%s, %s -> %s)', (context, theme, expected) => {
    expect(selectLogoVariant(context, theme)).toBe(expected)
  })

  it('renderiza o arquivo oficial com a proporção 755:205 e alt "BRASEA"', () => {
    render(
      <ThemeProvider defaultMode="light">
        <Logo height={41} />
      </ThemeProvider>,
    )
    const img = screen.getByRole('img', { name: 'BRASEA' })
    expect(img).toHaveAttribute('width', String(Math.round((41 * 755) / 205)))
    expect(img).toHaveAttribute('data-logo-variant', 'principal')
  })
})
