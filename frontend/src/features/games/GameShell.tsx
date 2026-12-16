import { ArrowLeft } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { ApiClientError } from '@/services/apiClient'

/** Common frame for one game screen: back link, title and an explanation when it can't be played. */
export function GameShell({ eventId, title, intro, children }: { eventId: string; title: string; intro?: ReactNode; children: ReactNode }) {
  return (
    <div className="mx-auto flex max-w-3xl flex-col gap-5">
      <Link to={`/app/events/${eventId}/games`} className="inline-flex items-center gap-1 self-start text-label text-ink-muted hover:text-ink">
        <ArrowLeft className="size-4" aria-hidden="true" />
        All activities
      </Link>
      <div>
        <h2 className="text-heading text-ink">{title}</h2>
        {intro && <p className="mt-1 text-body-sm text-ink-muted">{intro}</p>}
      </div>
      {children}
    </div>
  )
}

/** 403/422 from a game API mean "not for you / not now", shown as a calm empty state. */
export function GameError({ error, onRetry, what }: { error: unknown; onRetry: () => void; what: string }) {
  if (error instanceof ApiClientError && (error.status === 403 || error.status === 422)) {
    return <EmptyState title={`${what} isn’t available`} description={error.message} />
  }
  return <ErrorState title={`We couldn’t load ${what.toLowerCase()}`} error={error} onRetry={onRetry} />
}
