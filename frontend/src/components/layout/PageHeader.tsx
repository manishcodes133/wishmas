import { ChevronRight } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { cn } from '@/lib/cn'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

export interface Breadcrumb {
  label: string
  to?: string
}

export interface PageHeaderProps {
  title: string
  description?: ReactNode
  eyebrow?: string
  breadcrumbs?: Breadcrumb[]
  /** Primary page actions (right-aligned on desktop, below title on mobile). */
  actions?: ReactNode
  /** Use "h2" for a page nested inside a layout that already renders the h1 (e.g. event sections). */
  level?: 'h1' | 'h2'
  className?: string
}

/** Standard top-of-page heading for every authenticated page. Also sets the document title. */
export function PageHeader({ title, description, eyebrow, breadcrumbs, actions, level = 'h1', className }: PageHeaderProps) {
  useDocumentTitle(title)
  const Heading = level
  return (
    <header className={cn('mb-6 flex flex-col gap-4 sm:mb-8 sm:flex-row sm:items-end sm:justify-between', className)}>
      <div className="min-w-0">
        {breadcrumbs && breadcrumbs.length > 0 && (
          <nav aria-label="Breadcrumb" className="mb-2">
            <ol className="flex flex-wrap items-center gap-1 text-body-sm text-ink-muted">
              {breadcrumbs.map((crumb, index) => (
                <li key={`${crumb.label}-${index}`} className="flex items-center gap-1">
                  {index > 0 && <ChevronRight className="size-3.5" aria-hidden="true" />}
                  {crumb.to ? (
                    <Link to={crumb.to} className="rounded hover:text-ink hover:underline">
                      {crumb.label}
                    </Link>
                  ) : (
                    <span aria-current="page" className="text-ink">
                      {crumb.label}
                    </span>
                  )}
                </li>
              ))}
            </ol>
          </nav>
        )}
        {eyebrow && <p className="eyebrow mb-1 text-gold-ink">{eyebrow}</p>}
        <Heading className={level === 'h1' ? 'text-title text-ink' : 'text-heading text-ink'}>{title}</Heading>
        {description && <p className="mt-2 max-w-2xl text-body text-ink-muted">{description}</p>}
      </div>
      {actions && <div className="flex shrink-0 flex-wrap gap-2">{actions}</div>}
    </header>
  )
}

/** Titled group of content within a page. */
export function Section({
  title,
  description,
  actions,
  children,
  className,
}: {
  title: string
  description?: ReactNode
  actions?: ReactNode
  children: ReactNode
  className?: string
}) {
  return (
    <section className={cn('flex flex-col gap-4', className)}>
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h2 className="text-heading text-ink">{title}</h2>
          {description && <p className="mt-1 text-body-sm text-ink-muted">{description}</p>}
        </div>
        {actions}
      </div>
      {children}
    </section>
  )
}
