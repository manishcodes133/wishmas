import { RotateCcw, TriangleAlert } from 'lucide-react'
import { Button } from '@/components/ui/Button'
import { cn } from '@/lib/cn'
import { ApiClientError } from '@/services/apiClient'

interface ErrorStateProps {
  title?: string
  error?: unknown
  /** Overrides the error's message. */
  description?: string
  onRetry?: () => void
  /** "inline" for inside cards/sections; "page" for full-page failures. */
  variant?: 'inline' | 'page'
  className?: string
}

/** Standard error display. Shows the backend's safe message and the request id for support. */
export function ErrorState({ title = 'Something went wrong', error, description, onRetry, variant = 'inline', className }: ErrorStateProps) {
  const message = description ?? (error instanceof Error ? error.message : undefined)
  const requestId = error instanceof ApiClientError ? error.requestId : undefined

  return (
    <div
      role="alert"
      className={cn(
        'flex gap-3 rounded-card border border-red-200 bg-danger-soft p-4',
        variant === 'page' && 'flex-col items-center px-6 py-10 text-center',
        className,
      )}
    >
      <TriangleAlert className={cn('shrink-0 text-danger', variant === 'page' ? 'size-8' : 'mt-0.5 size-5')} aria-hidden="true" />
      <div className={cn('flex flex-col gap-1', variant === 'page' && 'items-center')}>
        <p className="text-label font-semibold text-red-900">{title}</p>
        {message && <p className="text-body-sm text-neutral-700">{message}</p>}
        {requestId && <p className="text-caption text-ink-muted">Reference: {requestId}</p>}
        {onRetry && (
          <Button variant="outline" size="sm" onClick={onRetry} leftIcon={<RotateCcw className="size-4" aria-hidden="true" />} className="mt-2 self-start">
            Try again
          </Button>
        )}
      </div>
    </div>
  )
}
