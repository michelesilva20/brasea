import { useEffect, useState, type MouseEvent, type ReactNode } from 'react'
import { ArrowRight, LoaderCircle } from 'lucide-react'

export function SecureAccessLink({ href, children }: { href: string; children: ReactNode }) {
  const [redirecting, setRedirecting] = useState(false)

  useEffect(() => {
    const reset = () => setRedirecting(false)
    window.addEventListener('pageshow', reset)
    return () => window.removeEventListener('pageshow', reset)
  }, [])

  function start(event: MouseEvent<HTMLAnchorElement>) {
    if (event.altKey || event.ctrlKey || event.metaKey || event.shiftKey || event.defaultPrevented)
      return
    if (redirecting) {
      event.preventDefault()
      return
    }
    setRedirecting(true)
  }

  return (
    <a
      href={href}
      onClick={start}
      aria-disabled={redirecting || undefined}
      aria-busy={redirecting || undefined}
      className="brasea-cta group inline-flex min-h-14 w-full items-center justify-center gap-2.5 rounded-full bg-primary px-7 text-[0.9375rem] font-semibold text-on-primary"
    >
      <span aria-live="polite">{redirecting ? 'Abrindo acesso seguro…' : children}</span>
      <span
        aria-hidden="true"
        className="inline-flex transition-transform duration-[var(--brasea-duration-hover)] ease-[var(--brasea-easing-standard)] group-hover:translate-x-[3px] motion-reduce:transition-none motion-reduce:group-hover:translate-x-0"
      >
        {redirecting ? (
          <LoaderCircle size={20} className="motion-safe:animate-spin" />
        ) : (
          <ArrowRight size={20} />
        )}
      </span>
    </a>
  )
}
