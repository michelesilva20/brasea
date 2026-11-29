import type { ComponentPropsWithRef, ElementType, HTMLAttributes, ReactNode } from 'react'
import { cn } from '../cn.ts'

export type HeadingSize = 'display' | 'h1' | 'h2' | 'h3'

const headingSizes: Record<HeadingSize, string> = {
  display:
    'text-[length:var(--brasea-font-size-display)] leading-[1.04] tracking-[-0.03em] font-extrabold',
  h1: 'text-[length:var(--brasea-font-size-h1)] leading-[1.12] tracking-[-0.02em] font-extrabold',
  h2: 'text-[length:var(--brasea-font-size-h2)] leading-[1.18] tracking-[-0.015em] font-bold',
  h3: 'text-[length:var(--brasea-font-size-h3)] leading-[1.25] tracking-[-0.01em] font-bold',
}

export interface HeadingProps extends ComponentPropsWithRef<'h1'> {
  /** Elemento semântico (h1–h6). */
  as?: 'h1' | 'h2' | 'h3' | 'h4' | 'h5' | 'h6'
  /** Escala visual, independente do nível semântico. */
  size?: HeadingSize
  children: ReactNode
}

export function Heading({ as: Tag = 'h2', size = 'h2', className, ...props }: HeadingProps) {
  return <Tag className={cn('m-0 text-fg', headingSizes[size], className)} {...props} />
}

export type TextVariant = 'body' | 'muted' | 'caption' | 'overline'

const textVariants: Record<TextVariant, string> = {
  body: 'text-base text-fg',
  muted: 'text-base text-fg-muted',
  caption: 'text-[length:var(--brasea-font-size-caption)] leading-4 text-fg-muted',
  overline:
    'text-[length:var(--brasea-font-size-caption)] leading-4 font-bold uppercase tracking-[0.16em] text-fg-muted',
}

export interface TextProps extends HTMLAttributes<HTMLElement> {
  as?: ElementType
  variant?: TextVariant
}

export function Text({ as: Tag = 'p', variant = 'body', className, ...props }: TextProps) {
  return <Tag className={cn('m-0', textVariants[variant], className)} {...props} />
}
