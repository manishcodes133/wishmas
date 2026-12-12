import { CalendarDays, Clock } from 'lucide-react'
import type { InputHTMLAttributes, ReactNode, Ref } from 'react'
import { cn } from '@/lib/cn'
import { controlStyles } from './controlStyles'
import { FieldShell } from './Field'

export type DateTimeMode = 'date' | 'time' | 'datetime'

const inputType: Record<DateTimeMode, string> = { date: 'date', time: 'time', datetime: 'datetime-local' }

export interface DateTimeFieldProps extends Omit<InputHTMLAttributes<HTMLInputElement>, 'type'> {
  label: ReactNode
  mode?: DateTimeMode
  hideLabel?: boolean
  hint?: ReactNode
  error?: string
  optional?: boolean
  containerClassName?: string
  ref?: Ref<HTMLInputElement>
}

/**
 * Date, time or local date-time selector built on native inputs: accessible by default, uses the
 * OS picker on mobile, and respects the user's locale. Values are ISO strings
 * (`2026-12-24`, `18:30`, `2026-12-24T18:30`); convert to an instant with the event's time zone
 * before sending to the API.
 */
export function DateTimeField({
  label,
  mode = 'date',
  hideLabel,
  hint,
  error,
  optional,
  required,
  id,
  className,
  containerClassName,
  ref,
  ...props
}: DateTimeFieldProps) {
  const Icon = mode === 'time' ? Clock : CalendarDays
  return (
    <FieldShell
      label={label}
      hideLabel={hideLabel}
      hint={hint}
      error={error}
      required={required}
      optional={optional}
      id={id}
      className={containerClassName}
    >
      {(a11y) => (
        <div className="relative">
          <Icon className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-ink-muted" aria-hidden="true" />
          <input
            ref={ref}
            type={inputType[mode]}
            required={required}
            className={controlStyles({
              invalid: !!error,
              className: cn('pl-10 [&::-webkit-calendar-picker-indicator]:cursor-pointer', className),
            })}
            {...a11y}
            {...props}
          />
        </div>
      )}
    </FieldShell>
  )
}
