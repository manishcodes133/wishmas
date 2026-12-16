import { CircleAlert, CircleCheck, Info, TriangleAlert } from 'lucide-react'
import type { ReactNode } from 'react'
import { cn } from '@/lib/cn'

export type AlertTone = 'info' | 'success' | 'warning' | 'danger'

const tones: Record<AlertTone, { box: string; icon: typeof Info; iconClass: string }> = {
  info: { box: 'border-blue-200 bg-info-soft', icon: Info, iconClass: 'text-info' },
  success: { box: 'border-[#b9dec6] bg-success-soft', icon: CircleCheck, iconClass: 'text-success' },
  warning: { box: 'border-gold-300 bg-warning-soft', icon: TriangleAlert, iconClass: 'text-warning' },
  danger: { box: 'border-red-200 bg-danger-soft', icon: CircleAlert, iconClass: 'text-danger' },
}

export interface AlertProps {
  tone?: AlertTone
  title?: string
  children?: ReactNode
  /** Optional action, e.g. a resend button. */
  action?: ReactNode
  className?: string
}

/**
 * Inline message. Danger and warning use role="alert" (announced immediately); info and success use
 * role="status" (announced politely).
 */
export function Alert({ tone = 'info', title, children, action, className }: AlertProps) {
  const { box, icon: Icon, iconClass } = tones[tone]
  return (
    <div role={tone === 'danger' || tone === 'warning' ? 'alert' : 'status'} className={cn('flex gap-3 rounded-card border p-4', box, className)}>
      <Icon className={cn('mt-0.5 size-5 shrink-0', iconClass)} aria-hidden="true" />
      <div className="min-w-0 flex-1">
        {title && <p className="text-label font-semibold text-ink">{title}</p>}
        {children && <div className={cn('text-body-sm text-neutral-700', title && 'mt-0.5')}>{children}</div>}
        {action && <div className="mt-3">{action}</div>}
      </div>
    </div>
  )
}
