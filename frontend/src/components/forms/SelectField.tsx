import { ChevronDown } from 'lucide-react'
import type { ReactNode, Ref, SelectHTMLAttributes } from 'react'
import { cn } from '@/lib/cn'
import { controlStyles } from './controlStyles'
import { FieldShell } from './Field'

export interface SelectOption {
  value: string
  label: string
  disabled?: boolean
}

export interface SelectFieldProps extends Omit<SelectHTMLAttributes<HTMLSelectElement>, 'children'> {
  label: ReactNode
  hideLabel?: boolean
  hint?: ReactNode
  error?: string
  optional?: boolean
  options: SelectOption[]
  /** Adds a first, empty option. */
  placeholder?: string
  containerClassName?: string
  ref?: Ref<HTMLSelectElement>
}

/**
 * Styled native select: fully keyboard/screen-reader accessible and uses the platform picker on
 * mobile. Use DropdownMenu for action menus, not for form values.
 */
export function SelectField({
  label,
  hideLabel,
  hint,
  error,
  optional,
  required,
  options,
  placeholder,
  id,
  className,
  containerClassName,
  ref,
  ...props
}: SelectFieldProps) {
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
          <select
            ref={ref}
            required={required}
            className={controlStyles({ invalid: !!error, className: cn('cursor-pointer appearance-none pr-10', className) })}
            {...a11y}
            {...props}
          >
            {placeholder !== undefined && <option value="">{placeholder}</option>}
            {options.map((option) => (
              <option key={option.value} value={option.value} disabled={option.disabled}>
                {option.label}
              </option>
            ))}
          </select>
          <ChevronDown
            className="pointer-events-none absolute right-3 top-1/2 size-4 -translate-y-1/2 text-ink-muted"
            aria-hidden="true"
          />
        </div>
      )}
    </FieldShell>
  )
}
