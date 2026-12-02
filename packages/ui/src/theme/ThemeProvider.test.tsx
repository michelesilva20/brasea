import { act, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { ThemeToggle } from '../components/ThemeToggle.tsx'
import { ThemeProvider, useTheme } from './ThemeProvider.tsx'

type Listener = () => void

function mockSystemTheme(initialDark: boolean) {
  let dark = initialDark
  const listeners = new Set<Listener>()
  vi.stubGlobal('matchMedia', (query: string) => ({
    get matches() {
      return query.includes('prefers-color-scheme') ? dark : false
    },
    media: query,
    addEventListener: (_: string, listener: Listener) => listeners.add(listener),
    removeEventListener: (_: string, listener: Listener) => listeners.delete(listener),
  }))
  return {
    set(next: boolean) {
      dark = next
      listeners.forEach((listener) => listener())
    },
  }
}

function Probe() {
  const { mode, resolvedTheme } = useTheme()
  return (
    <p data-testid="probe">
      {mode}:{resolvedTheme}
    </p>
  )
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('ThemeProvider', () => {
  it('segue o sistema por padrão e aplica data-theme', () => {
    mockSystemTheme(true)
    render(
      <ThemeProvider>
        <Probe />
      </ThemeProvider>,
    )
    expect(screen.getByTestId('probe')).toHaveTextContent('system:dark')
    expect(document.documentElement.dataset['theme']).toBe('dark')
  })

  it('reage à mudança do sistema enquanto o modo é "system"', () => {
    const system = mockSystemTheme(false)
    render(
      <ThemeProvider>
        <Probe />
      </ThemeProvider>,
    )
    expect(screen.getByTestId('probe')).toHaveTextContent('system:light')
    act(() => system.set(true))
    expect(screen.getByTestId('probe')).toHaveTextContent('system:dark')
  })

  it('restaura a preferência persistida', () => {
    mockSystemTheme(false)
    window.localStorage.setItem('brasea.theme', 'dark')
    render(
      <ThemeProvider>
        <Probe />
      </ThemeProvider>,
    )
    expect(screen.getByTestId('probe')).toHaveTextContent('dark:dark')
  })

  it('ignora valores inválidos no armazenamento', () => {
    mockSystemTheme(false)
    window.localStorage.setItem('brasea.theme', 'neon')
    render(
      <ThemeProvider>
        <Probe />
      </ThemeProvider>,
    )
    expect(screen.getByTestId('probe')).toHaveTextContent('system:light')
  })

  it('o ThemeToggle alterna o tema e persiste somente a preferência visual', async () => {
    mockSystemTheme(false)
    render(
      <ThemeProvider>
        <ThemeToggle />
        <Probe />
      </ThemeProvider>,
    )
    await userEvent.click(screen.getByRole('button', { name: 'Ativar tema escuro' }))
    expect(document.documentElement.dataset['theme']).toBe('dark')
    expect(window.localStorage.getItem('brasea.theme')).toBe('dark')
    expect(window.localStorage.length).toBe(1)

    await userEvent.click(screen.getByRole('button', { name: 'Ativar tema claro' }))
    expect(document.documentElement.dataset['theme']).toBe('light')
    expect(window.localStorage.getItem('brasea.theme')).toBe('light')
  })

  it('useTheme fora do provedor lança erro explicativo', () => {
    vi.spyOn(console, 'error').mockImplementation(() => undefined)
    expect(() => render(<Probe />)).toThrow(/ThemeProvider/)
  })
})
