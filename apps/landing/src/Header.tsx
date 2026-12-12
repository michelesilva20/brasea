import { useEffect, useRef, useState } from 'react'
import { ArrowUpRight, Menu, SunMoon, X } from 'lucide-react'
import { logos } from '@brasea/brand-assets'
import { navigation } from './content'
import { recordInteraction } from './interaction'

const themeKey = 'brasea.landing.theme'
type Theme = 'light' | 'dark' | 'system'

function ThemeControl() {
  const control = useRef<HTMLSelectElement>(null)
  useEffect(() => {
    if (!control.current) return
    try {
      const stored = localStorage.getItem(themeKey)
      if (stored === 'light' || stored === 'dark') control.current.value = stored
    } catch {
      /* A preferência pode ser aplicada sem persistência. */
    }
    const media = matchMedia('(prefers-color-scheme: dark)')
    const update = () => {
      if (control.current?.value === 'system') {
        document.documentElement.dataset.theme = media.matches ? 'dark' : 'light'
      }
    }
    media.addEventListener('change', update)
    return () => media.removeEventListener('change', update)
  }, [])

  function setTheme(theme: Theme) {
    document.documentElement.dataset.theme =
      theme === 'system'
        ? matchMedia('(prefers-color-scheme: dark)').matches
          ? 'dark'
          : 'light'
        : theme
    try {
      localStorage.setItem(themeKey, theme)
    } catch {
      /* O tema continua ativo na página atual. */
    }
  }

  return (
    <label className="theme-control">
      <SunMoon size={17} aria-hidden="true" />
      <span className="sr-only">Tema</span>
      <select
        ref={control}
        defaultValue="system"
        onChange={(event) => setTheme(event.target.value as Theme)}
      >
        <option value="system">Sistema</option>
        <option value="light">Claro</option>
        <option value="dark">Escuro</option>
      </select>
    </label>
  )
}

export function Header() {
  const [open, setOpen] = useState(false)
  const [current, setCurrent] = useState('')
  const menuButton = useRef<HTMLButtonElement>(null)
  const menu = useRef<HTMLElement>(null)

  useEffect(() => {
    const sections = navigation
      .map(([, id]) => document.getElementById(id))
      .filter((section) => section !== null)
    let frame: number | undefined
    const update = () => {
      frame = undefined
      const visible = sections.find((section) => {
        const { top, bottom } = section.getBoundingClientRect()
        return top <= 115 && bottom > 115
      })
      setCurrent(visible?.id ?? '')
    }
    const scheduleUpdate = () => {
      frame ??= requestAnimationFrame(update)
    }
    window.addEventListener('scroll', scheduleUpdate, { passive: true })
    window.addEventListener('resize', scheduleUpdate)
    update()
    const desktop = matchMedia('(min-width: 901px)')
    const closeAtDesktop = () => {
      if (desktop.matches) setOpen(false)
    }
    desktop.addEventListener('change', closeAtDesktop)
    return () => {
      window.removeEventListener('scroll', scheduleUpdate)
      window.removeEventListener('resize', scheduleUpdate)
      if (frame !== undefined) cancelAnimationFrame(frame)
      desktop.removeEventListener('change', closeAtDesktop)
    }
  }, [])

  useEffect(() => {
    if (!open) return
    menu.current?.querySelector('a')?.focus()
    const onEscape = (event: KeyboardEvent) => {
      if (event.key !== 'Escape') return
      setOpen(false)
      menuButton.current?.focus()
    }
    document.addEventListener('keydown', onEscape)
    return () => document.removeEventListener('keydown', onEscape)
  }, [open])

  function navigate(id: string) {
    if (open) {
      setOpen(false)
      document.getElementById(id)?.focus({ preventScroll: true })
    }
    setCurrent(id)
  }

  return (
    <header className="site-header cinematic">
      <div className="wrap header-inner">
        <a
          href="#inicio"
          className="wordmark"
          aria-label="BRASEA, início"
          onClick={() => navigate('inicio')}
        >
          <img src={logos.negativo} width="755" height="205" alt="" />
        </a>
        <nav
          ref={menu}
          aria-label="Navegação principal"
          id="menu-principal"
          className={open ? 'site-nav is-open' : 'site-nav'}
        >
          {navigation.map(([label, id]) => (
            <a
              key={id}
              href={'#' + id}
              onClick={() => navigate(id)}
              aria-current={current === id ? 'location' : undefined}
            >
              {label}
            </a>
          ))}
        </nav>
        <div className="header-actions">
          <ThemeControl />
          <a
            className="header-cta"
            href="#plataforma"
            onClick={() => recordInteraction('cta', 'header')}
          >
            Conheça a BRASEA <ArrowUpRight size={16} aria-hidden="true" />
          </a>
          <button
            ref={menuButton}
            type="button"
            className="icon-button mobile-menu"
            aria-controls="menu-principal"
            aria-expanded={open}
            aria-label={open ? 'Fechar menu' : 'Abrir menu'}
            onClick={() => setOpen(!open)}
          >
            {open ? <X aria-hidden="true" /> : <Menu aria-hidden="true" />}
          </button>
        </div>
      </div>
    </header>
  )
}
