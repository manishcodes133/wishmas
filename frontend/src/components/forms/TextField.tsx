import type { InputHTMLAttributes, ReactNode, Ref } from 'react'
import { cn } from '@/lib/cn'
import { controlStyles } from './controlStyles'
import { FieldShell } from './Field'

export interface TextFieldProps extends Omit<InputHTMLAttributes<HTMLInputElement>, 'size'> {
  label: ReactNode
  hideLabel?: boolean
  hint?: ReactNode
  error?: string
  optional?: boolean
  /** Icon or text rendered inside the input on the left (decorative). */
  leading?: ReactNode
  /** Element rendered inside the input on the right (e.g. a clear button or unit). */
  trailing?: ReactNode
  containerClassName?: string
  ref?: Ref<HTMLInputElement>
}

/** Labelled single-line input. Spread `form.register('field')` from React Hook Form onto it. */
export function TextField({
  label,
  hideLabel,
  hint,
  error,
  optional,
  required,
  leading,
  trailing,
  id,
  className,
  containerClassName,
  ref,
  ...props
}: TextFieldProps) {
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
          {leading && (
            <span className="pointer-events-none absolute inset-y-0 left-3 flex items-center text-ink-muted [&_svg]:size-4">
              {leading}
            </span>
          )}
          <input
            ref={ref}
            required={required}
            className={controlStyles({ invalid: !!error, className: cn(leading != null && 'pl-10', trailing != null && 'pr-11', className) })}
            {...a11y}
            {...props}
          />
          {trailing && <span className="absolute inset-y-0 right-1 flex items-center">{trailing}</span>}
        </div>
      )}
    </FieldShell>
  )
}
