import { useState, type ChangeEvent, type ReactNode, type Ref, type TextareaHTMLAttributes } from 'react'
import { cn } from '@/lib/cn'
import { controlStyles } from './controlStyles'
import { FieldShell } from './Field'

export interface TextareaFieldProps extends TextareaHTMLAttributes<HTMLTextAreaElement> {
  label: ReactNode
  hideLabel?: boolean
  hint?: ReactNode
  error?: string
  optional?: boolean
  /** Show a live "n / maxLength" counter. Requires maxLength. */
  showCount?: boolean
  containerClassName?: string
  ref?: Ref<HTMLTextAreaElement>
}

export function TextareaField({
  label,
  hideLabel,
  hint,
  error,
  optional,
  required,
  showCount,
  maxLength,
  rows = 4,
  id,
  className,
  containerClassName,
  onChange,
  ref,
  ...props
}: TextareaFieldProps) {
  const initialLength = String(props.value ?? props.defaultValue ?? '').length
  const [length, setLength] = useState(initialLength)

  const handleChange = (event: ChangeEvent<HTMLTextAreaElement>) => {
    setLength(event.target.value.length)
    onChange?.(event)
  }

  const counter = showCount && maxLength ? (
    <span className={cn('tabular-nums', length > maxLength * 0.9 && 'text-warning')} aria-live="polite">
      {length} / {maxLength}
    </span>
  ) : null

  return (
    <FieldShell
      label={label}
      hideLabel={hideLabel}
      hint={
        hint || counter ? (
          <span className="flex justify-between gap-4">
            <span>{hint}</span>
            {counter}
          </span>
        ) : undefined
      }
      error={error}
      required={required}
      optional={optional}
      id={id}
      className={containerClassName}
    >
      {(a11y) => (
        <textarea
          ref={ref}
          rows={rows}
          required={required}
          maxLength={maxLength}
          onChange={handleChange}
          className={controlStyles({ invalid: !!error, className: cn('resize-y py-2.5', className) })}
          {...a11y}
          {...props}
        />
      )}
    </FieldShell>
  )
}
