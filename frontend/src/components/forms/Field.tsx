import { useId, type ReactNode } from 'react'
import { cn } from '@/lib/cn'

export interface FieldA11y {
  id: string
  'aria-invalid'?: true
  'aria-describedby'?: string
  'aria-required'?: true
}

export interface FieldShellProps {
  label: ReactNode
  /** Visually hide the label (still announced by screen readers). */
  hideLabel?: boolean
  hint?: ReactNode
  error?: string
  required?: boolean
  optional?: boolean
  id?: string
  className?: string
  /** Receives the props that wire the control to its label, hint and error. */
  children: (a11y: FieldA11y) => ReactNode
}

/**
 * Label + control + hint/error, with ids and ARIA wiring handled once. All form components are
 * built on it, so labels are never forgotten and errors are always announced.
 */
export function FieldShell({ label, hideLabel, hint, error, required, optional, id, className, children }: FieldShellProps) {
  const generatedId = useId()
  const controlId = id ?? generatedId
  const hintId = hint ? `${controlId}-hint` : undefined
  const errorId = error ? `${controlId}-error` : undefined
  const describedBy = [hintId, errorId].filter(Boolean).join(' ') || undefined

  return (
    <div className={cn('flex flex-col gap-1.5', className)}>
      <label htmlFor={controlId} className={cn('text-label text-ink', hideLabel && 'sr-only')}>
        {label}
        {required && (
          <span className="ml-0.5 text-danger" aria-hidden="true">
            *
          </span>
        )}
        {optional && <span className="ml-1.5 text-helper font-normal text-ink-muted">(optional)</span>}
      </label>
      {children({
        id: controlId,
        'aria-invalid': error ? true : undefined,
        'aria-describedby': describedBy,
        'aria-required': required ? true : undefined,
      })}
      {hint && (
        <p id={hintId} className="text-helper text-ink-muted">
          {hint}
        </p>
      )}
      {error && (
        <p id={errorId} role="alert" className="text-helper font-medium text-danger">
          {error}
        </p>
      )}
    </div>
  )
}
