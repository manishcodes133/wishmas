import type { HTMLAttributes, TdHTMLAttributes, ThHTMLAttributes } from 'react'
import { cn } from '@/lib/cn'

/**
 * Table primitives. The wrapper scrolls horizontally on small screens so the page never
 * overflows; give it an accessible name with `caption` (visible or sr-only).
 */
export function Table({
  caption,
  hideCaption,
  className,
  children,
  ...props
}: HTMLAttributes<HTMLTableElement> & { caption?: string; hideCaption?: boolean }) {
  return (
    <div className="w-full overflow-x-auto rounded-card border border-border bg-surface shadow-card">
      <table className={cn('w-full border-collapse text-left text-body-sm', className)} {...props}>
        {caption && (
          <caption className={cn('px-4 pt-4 text-left text-subheading text-ink', hideCaption && 'sr-only')}>{caption}</caption>
        )}
        {children}
      </table>
    </div>
  )
}

export function TableHead({ className, ...props }: HTMLAttributes<HTMLTableSectionElement>) {
  return <thead className={cn('border-b border-border bg-surface-muted/60', className)} {...props} />
}

export function TableBody({ className, ...props }: HTMLAttributes<HTMLTableSectionElement>) {
  return <tbody className={cn('divide-y divide-border', className)} {...props} />
}

export function TableRow({ className, ...props }: HTMLAttributes<HTMLTableRowElement>) {
  return <tr className={cn('transition-colors hover:bg-primary-soft/50', className)} {...props} />
}

export function TableHeaderCell({ className, scope = 'col', ...props }: ThHTMLAttributes<HTMLTableCellElement>) {
  return (
    <th
      scope={scope}
      className={cn('whitespace-nowrap px-4 py-3 text-caption font-semibold uppercase tracking-wider text-ink-muted', className)}
      {...props}
    />
  )
}

export function TableCell({ className, ...props }: TdHTMLAttributes<HTMLTableCellElement>) {
  return <td className={cn('px-4 py-3 align-middle text-ink', className)} {...props} />
}
