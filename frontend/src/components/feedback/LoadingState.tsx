import { Spinner } from './Progress'

/** Inline "busy" indicator with text. For layout-shaped placeholders use the Skeleton components. */
export function LoadingState({ label = 'Loading…', className }: { label?: string; className?: string }) {
  return (
    <div role="status" className={className}>
      <span className="flex items-center gap-2 text-body-sm text-ink-muted">
        <Spinner size="sm" />
        <span>{label}</span>
      </span>
    </div>
  )
}
