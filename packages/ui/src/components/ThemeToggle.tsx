import { Moon, Sun } from 'lucide-react'
import { useTheme } from '../theme/ThemeProvider.tsx'
import { IconButton } from './IconButton.tsx'

/** Alterna entre tema claro e escuro e persiste somente a preferência visual. */
export function ThemeToggle({ className }: { className?: string }) {
  const { resolvedTheme, toggle } = useTheme()
  const toDark = resolvedTheme === 'light'
  return (
    <IconButton
      variant="outline"
      className={className}
      label={toDark ? 'Ativar tema escuro' : 'Ativar tema claro'}
      icon={toDark ? <Moon size={20} /> : <Sun size={20} />}
      onClick={toggle}
      data-testid="theme-toggle"
    />
  )
}
