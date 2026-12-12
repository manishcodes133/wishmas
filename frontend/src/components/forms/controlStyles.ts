import { cn } from '@/lib/cn'

/** Shared input surface so every control (input, textarea, select, date) looks identical. */
export function controlStyles({ invalid, className }: { invalid?: boolean; className?: string } = {}) {
  return cn(
    'block w-full rounded-control border bg-surface px-3.5 text-body text-ink shadow-card',
    'placeholder:text-ink-subtle transition-[border-color,box-shadow] duration-150',
    'hover:border-neutral-400 focus:border-primary focus:outline-none focus:ring-3 focus:ring-green-200',
    'disabled:cursor-not-allowed disabled:bg-surface-muted disabled:text-ink-muted',
    // 16px text prevents iOS zoom-on-focus; min height doubles as touch target.
    'min-h-11 sm:text-body-sm',
    invalid
      ? 'border-danger hover:border-danger focus:border-danger focus:ring-red-100'
      : 'border-border-strong',
    className,
  )
}
