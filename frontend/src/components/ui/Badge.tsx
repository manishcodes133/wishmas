import type { HTMLAttributes } from 'react'
import { cn } from '@/lib/cn'

export type BadgeTone = 'neutral' | 'primary' | 'success' | 'warning' | 'danger' | 'info' | 'gold'

const tones: Record<BadgeTone, { badge: string; dot: string }> = {
  neutral: { badge: 'bg-surface-muted text-neutral-700 ring-border', dot: 'bg-neutral-400' },
  primary: { badge: 'bg-secondary-soft text-primary ring-green-200', dot: 'bg-primary' },
  success: { badge: 'bg-success-soft text-success ring-green-200', dot: 'bg-success' },
  warning: { badge: 'bg-warning-soft text-warning ring-gold-200', dot: 'bg-gold-500' },
  danger: { badge: 'bg-danger-soft text-danger ring-red-200', dot: 'bg-danger' },
  info: { badge: 'bg-info-soft text-info ring-blue-200', dot: 'bg-info' },
  gold: { badge: 'bg-gold-50 text-gold-ink ring-gold-300', dot: 'bg-gold' },
}

export interface BadgeProps extends HTMLAttributes<HTMLSpanElement> {
  tone?: BadgeTone
  /** Leading status dot. */
  dot?: boolean
  size?: 'sm' | 'md'
}

/** Status / category label. Colour is never the only signal: always include text. */
export function Badge({ tone = 'neutral', dot, size = 'md', className, children, ...props }: BadgeProps) {
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 whitespace-nowrap rounded-full font-medium ring-1 ring-inset',
        size === 'sm' ? 'px-2 py-0.5 text-caption' : 'px-2.5 py-0.5 text-helper',
        tones[tone].badge,
        className,
      )}
      {...props}
    >
      {dot && <span className={cn('size-1.5 rounded-full', tones[tone].dot)} aria-hidden="true" />}
      {children}
    </span>
  )
}
