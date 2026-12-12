import { Check } from 'lucide-react'
import { motion } from 'framer-motion'
import { cn } from '@/lib/cn'

const spinnerSizes = { sm: 'size-4 border-2', md: 'size-6 border-2', lg: 'size-10 border-3' }

/** Decorative spinner; pair with visible or sr-only text (see LoadingState). */
export function Spinner({ size = 'md', className }: { size?: keyof typeof spinnerSizes; className?: string }) {
  return (
    <span
      aria-hidden="true"
      className={cn('inline-block animate-spin rounded-full border-green-200 border-t-primary', spinnerSizes[size], className)}
    />
  )
}

export type ProgressTone = 'primary' | 'gold' | 'accent'

const barTones: Record<ProgressTone, string> = {
  primary: 'bg-primary',
  gold: 'bg-gold',
  accent: 'bg-accent',
}

export interface ProgressBarProps {
  /** 0–max. Omit for an indeterminate bar. */
  value?: number
  max?: number
  label: string
  showValue?: boolean
  tone?: ProgressTone
  size?: 'sm' | 'md'
  className?: string
}

export function ProgressBar({ value, max = 100, label, showValue, tone = 'primary', size = 'md', className }: ProgressBarProps) {
  const determinate = typeof value === 'number'
  const percent = determinate ? Math.min(100, Math.max(0, (value / max) * 100)) : 0

  return (
    <div className={cn('flex flex-col gap-1.5', className)}>
      <div className="flex items-center justify-between text-label">
        <span className="text-ink">{label}</span>
        {showValue && determinate && <span className="tabular-nums text-ink-muted">{Math.round(percent)}%</span>}
      </div>
      <div
        role="progressbar"
        aria-label={label}
        aria-valuemin={determinate ? 0 : undefined}
        aria-valuemax={determinate ? max : undefined}
        aria-valuenow={determinate ? value : undefined}
        className={cn('overflow-hidden rounded-full bg-surface-muted', size === 'sm' ? 'h-1.5' : 'h-2.5')}
      >
        {determinate ? (
          <motion.div
            className={cn('h-full rounded-full', barTones[tone])}
            initial={false}
            animate={{ width: `${percent}%` }}
            transition={{ duration: 0.5, ease: [0.22, 1, 0.36, 1] }}
          />
        ) : (
          <div className={cn('h-full w-1/3 animate-pulse rounded-full', barTones[tone])} />
        )}
      </div>
    </div>
  )
}

export interface Step {
  id: string
  label: string
  description?: string
}

/**
 * Multi-step progress, e.g. the event lifecycle (Setup → Invitations → Wishlists → Draw → Exchange
 * → Reveal). Horizontal from `sm`, vertical on small screens.
 */
export function Stepper({ steps, currentIndex, className }: { steps: Step[]; currentIndex: number; className?: string }) {
  return (
    <ol className={cn('flex flex-col gap-4 sm:flex-row sm:gap-0', className)} aria-label="Progress">
      {steps.map((step, index) => {
        const state = index < currentIndex ? 'complete' : index === currentIndex ? 'current' : 'upcoming'
        return (
          <li key={step.id} className="relative flex gap-3 sm:flex-1 sm:flex-col sm:items-center sm:text-center" aria-current={state === 'current' ? 'step' : undefined}>
            {index < steps.length - 1 && (
              <span
                aria-hidden="true"
                className={cn(
                  'absolute hidden h-0.5 sm:left-[calc(50%+1.25rem)] sm:right-[calc(-50%+1.25rem)] sm:top-4 sm:block',
                  index < currentIndex ? 'bg-primary' : 'bg-border',
                )}
              />
            )}
            <span
              className={cn(
                'relative z-10 flex size-8 shrink-0 items-center justify-center rounded-full text-label font-semibold ring-4 ring-background',
                state === 'complete' && 'bg-primary text-primary-ink',
                state === 'current' && 'bg-surface text-primary ring-green-100 outline-2 outline-primary',
                state === 'upcoming' && 'bg-surface-muted text-ink-muted',
              )}
            >
              {state === 'complete' ? <Check className="size-4" aria-hidden="true" /> : index + 1}
            </span>
            <span className="flex flex-col sm:mt-2">
              <span className={cn('text-label', state === 'upcoming' ? 'text-ink-muted' : 'text-ink')}>
                {step.label}
                <span className="sr-only"> ({state})</span>
              </span>
              {step.description && <span className="text-helper text-ink-muted">{step.description}</span>}
            </span>
          </li>
        )
      })}
    </ol>
  )
}
