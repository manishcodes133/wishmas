import { ChevronLeft, ChevronRight } from 'lucide-react'
import { cn } from '@/lib/cn'
import { getPaginationRange } from './paginationRange'

export interface PaginationProps {
  /** Zero-based current page. */
  page: number
  totalPages: number
  onPageChange: (page: number) => void
  totalItems?: number
  pageSize?: number
  label?: string
  className?: string
}

const pageButton =
  'inline-flex min-w-10 h-10 items-center justify-center rounded-control px-2 text-label transition-colors focus-visible:outline-2 focus-visible:outline-focus disabled:pointer-events-none disabled:opacity-40 pointer-coarse:h-11 pointer-coarse:min-w-11'

export function Pagination({ page, totalPages, onPageChange, totalItems, pageSize, label = 'Pagination', className }: PaginationProps) {
  if (totalPages <= 1 && totalItems === undefined) return null
  const items = getPaginationRange(page, totalPages)
  const from = totalItems !== undefined && pageSize ? Math.min(totalItems, page * pageSize + 1) : undefined
  const to = totalItems !== undefined && pageSize ? Math.min(totalItems, (page + 1) * pageSize) : undefined

  return (
    <nav aria-label={label} className={cn('flex flex-col items-center justify-between gap-3 sm:flex-row', className)}>
      {totalItems !== undefined && from !== undefined ? (
        <p className="text-body-sm text-ink-muted">
          Showing <span className="font-medium text-ink">{from}</span>–<span className="font-medium text-ink">{to}</span> of{' '}
          <span className="font-medium text-ink">{totalItems}</span>
        </p>
      ) : (
        <span />
      )}
      {totalPages > 1 && (
        <ul className="flex items-center gap-1">
          <li>
            <button type="button" className={cn(pageButton, 'hover:bg-surface-muted')} onClick={() => onPageChange(page - 1)} disabled={page <= 0} aria-label="Previous page">
              <ChevronLeft className="size-4" aria-hidden="true" />
            </button>
          </li>
          {items.map((item) =>
            typeof item === 'number' ? (
              <li key={item} className={cn(Math.abs(item - page) > 1 && item !== 0 && item !== totalPages - 1 && 'hidden sm:block')}>
                <button
                  type="button"
                  onClick={() => onPageChange(item)}
                  aria-current={item === page ? 'page' : undefined}
                  aria-label={`Page ${item + 1}`}
                  className={cn(pageButton, item === page ? 'bg-primary text-primary-ink shadow-card' : 'text-ink hover:bg-surface-muted')}
                >
                  {item + 1}
                </button>
              </li>
            ) : (
              <li key={item} aria-hidden="true" className="px-1 text-ink-subtle">
                …
              </li>
            ),
          )}
          <li>
            <button type="button" className={cn(pageButton, 'hover:bg-surface-muted')} onClick={() => onPageChange(page + 1)} disabled={page >= totalPages - 1} aria-label="Next page">
              <ChevronRight className="size-4" aria-hidden="true" />
            </button>
          </li>
        </ul>
      )}
    </nav>
  )
}
