import type { ComponentPropsWithRef, ElementType, HTMLAttributes, ReactNode } from 'react'
import { cn } from '../cn.ts'

export type HeadingSize = 'display' | 'title' | 'h1' | 'h2' | 'h3'

const headingSizes: Record<HeadingSize, string> = {
  /** Título de experiência (42–48 px fluido; 32 px abaixo de 360 px), usado na autenticação. */
  title:
    'text-[length:clamp(2.375rem,1.85rem+1.4vw,3rem)] max-[359px]:text-[length:2rem] leading-[1.15] tracking-[-0.04em] [word-spacing:0.06em] font-bold',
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

export type TextVariant = 'body' | 'lead' | 'muted' | 'caption' | 'small' | 'overline'

const textVariants: Record<TextVariant, string> = {
  body: 'text-base text-fg',
  /** Texto de apoio de destaque (17–19 px). */
  lead: 'text-[length:clamp(1.0625rem,1rem+0.2vw,1.1875rem)] leading-[1.5] text-fg-muted',
  muted: 'text-base text-fg-muted',
  caption: 'text-[length:var(--brasea-font-size-caption)] leading-4 text-fg-muted',
  /** Nota discreta (13 px). */
  small: 'text-[0.8125rem] leading-5 text-fg-muted',
  overline: 'text-[0.75rem] leading-4 font-bold uppercase tracking-[0.22em] text-fg-muted',
}

export interface TextProps extends HTMLAttributes<HTMLElement> {
  as?: ElementType
  variant?: TextVariant
}

export function Text({ as: Tag = 'p', variant = 'body', className, ...props }: TextProps) {
  return <Tag className={cn('m-0', textVariants[variant], className)} {...props} />
}
