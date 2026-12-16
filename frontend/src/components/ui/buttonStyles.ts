import { cn } from '@/lib/cn'

export type ButtonVariant = 'primary' | 'secondary' | 'outline' | 'ghost' | 'danger' | 'festive'
export type ButtonSize = 'sm' | 'md' | 'lg' | 'icon' | 'icon-sm'

const base =
  'relative inline-flex shrink-0 select-none items-center justify-center gap-2 whitespace-nowrap rounded-control font-medium ' +
  'transition-[background-color,border-color,color,box-shadow,transform] duration-150 ease-festive ' +
  'focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-focus ' +
  'active:scale-[0.98] disabled:pointer-events-none disabled:opacity-55 aria-disabled:pointer-events-none aria-disabled:opacity-55'

const variants: Record<ButtonVariant, string> = {
  primary: 'bg-primary text-primary-ink hover:bg-primary-hover hover:shadow-raised shine',
  secondary: 'bg-secondary-soft text-primary hover:bg-secondary-soft/60',
  outline: 'border border-border-strong bg-surface text-ink hover:border-primary hover:bg-primary-soft',
  ghost: 'text-ink hover:bg-surface-muted',
  danger: 'bg-accent text-white hover:bg-accent-hover shine',
  festive: 'bg-accent text-white ring-1 ring-gold-300 ring-offset-2 ring-offset-transparent hover:bg-accent-hover shine',
}

// Every size is at least 40px tall; md/lg meet the 44px touch target on coarse pointers.
const sizes: Record<ButtonSize, string> = {
  sm: 'h-9 px-3 text-body-sm pointer-coarse:h-11',
  md: 'h-11 px-4 text-body-sm',
  lg: 'h-12 px-6 text-body',
  icon: 'size-11',
  'icon-sm': 'size-9 pointer-coarse:size-11',
}

export interface ButtonStyleOptions {
  variant?: ButtonVariant
  size?: ButtonSize
  fullWidth?: boolean
  className?: string
}

/** Class names for anything that should look like a button (links, file-input labels…). */
export function buttonStyles({ variant = 'primary', size = 'md', fullWidth, className }: ButtonStyleOptions = {}) {
  return cn(base, variants[variant], sizes[size], fullWidth && 'w-full', className)
}
