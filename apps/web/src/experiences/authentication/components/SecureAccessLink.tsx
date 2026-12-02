import type { ReactNode } from 'react'
import { ArrowRight } from 'lucide-react'

export function SecureAccessLink({ href, children }: { href: string; children: ReactNode }) {
  return (
    <a
      href={href}
      className="brasea-cta group inline-flex min-h-14 w-full items-center justify-center gap-2.5 rounded-full bg-primary px-7 text-[0.9375rem] font-semibold text-on-primary"
    >
      {children}
      <span
        aria-hidden="true"
        className="inline-flex transition-transform duration-[var(--brasea-duration-hover)] ease-[var(--brasea-easing-standard)] group-hover:translate-x-[3px] motion-reduce:transition-none motion-reduce:group-hover:translate-x-0"
      >
        <ArrowRight size={20} />
      </span>
    </a>
  )
}
