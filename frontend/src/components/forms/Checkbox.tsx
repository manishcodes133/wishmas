import { Check } from 'lucide-react'
import { useId, type InputHTMLAttributes, type ReactNode, type Ref } from 'react'
import { cn } from '@/lib/cn'

export interface CheckboxProps extends Omit<InputHTMLAttributes<HTMLInputElement>, 'type'> {
  label: ReactNode
  description?: ReactNode
  error?: string
  ref?: Ref<HTMLInputElement>
}

/** Native checkbox with a custom box; the whole row is the click/touch target. */
export function Checkbox({ label, description, error, id, className, ref, ...props }: CheckboxProps) {
  const generatedId = useId()
  const inputId = id ?? generatedId
  const descriptionId = description ? `${inputId}-description` : undefined
  const errorId = error ? `${inputId}-error` : undefined

  return (
    <div className={cn('flex flex-col gap-1', className)}>
      <label htmlFor={inputId} className="group flex min-h-11 cursor-pointer items-start gap-3 py-1">
        <span className="relative mt-0.5 flex size-5 shrink-0">
          <input
            ref={ref}
            id={inputId}
            type="checkbox"
            aria-invalid={error ? true : undefined}
            aria-describedby={[descriptionId, errorId].filter(Boolean).join(' ') || undefined}
            className="peer size-5 cursor-pointer appearance-none rounded-md border border-border-strong bg-surface transition-colors checked:border-primary checked:bg-primary focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-focus disabled:cursor-not-allowed disabled:opacity-50"
            {...props}
          />
          <Check
            className="pointer-events-none absolute inset-0 m-auto size-3.5 text-white opacity-0 peer-checked:opacity-100"
            strokeWidth={3}
            aria-hidden="true"
          />
        </span>
        <span className="flex flex-col">
          <span className="text-label text-ink">{label}</span>
          {description && (
            <span id={descriptionId} className="text-helper text-ink-muted">
              {description}
            </span>
          )}
        </span>
      </label>
      {error && (
        <p id={errorId} role="alert" className="pl-8 text-helper font-medium text-danger">
          {error}
        </p>
      )}
    </div>
  )
}
