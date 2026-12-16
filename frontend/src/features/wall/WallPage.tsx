import { MessagesSquare, Pin } from 'lucide-react'
import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { Button, ButtonLink } from '@/components/ui/Button'
import { cn } from '@/lib/cn'
import { useCurrentEvent } from '@/features/events/useCurrentEvent'
import { ApiClientError } from '@/services/apiClient'
import { useFeed, useWall } from './hooks'
import { ModerationPanel } from './ModerationPanel'
import { PostCard } from './PostCard'
import { PostComposer } from './PostComposer'
import type { WallFilter, WallInfo } from './types'
import { WallReportDialog, type ReportTarget } from './WallReportDialog'

type View = WallFilter | 'REVIEW'

/** The event's Christmas Wall: composer, pinned announcements, feed and (organizers) the review queue. */
export function WallPage() {
  const event = useCurrentEvent()
  const wall = useWall(event.id)
  const [view, setView] = useState<View>('ALL')
  const [reporting, setReporting] = useState<ReportTarget | null>(null)
  const [now] = useState(() => Date.now())

  if (wall.isPending) return <SkeletonList rows={4} />
  if (wall.isError) {
    const status = wall.error instanceof ApiClientError ? wall.error.status : 0
    if (status === 403) {
      return (
        <EmptyState
          icon={<MessagesSquare aria-hidden="true" />}
          title="The wall is for confirmed participants"
          description="Join the event and, once you’re confirmed, you can see and post on its Christmas Wall."
        />
      )
    }
    return <ErrorState title="We couldn’t load the Christmas Wall" error={wall.error} onRetry={() => void wall.refetch()} />
  }

  const info = wall.data
  if (!info.enabled) {
    return (
      <EmptyState
        icon={<MessagesSquare aria-hidden="true" />}
        title="The Christmas Wall is turned off"
        description={event.permissions.isOrganizer ? 'Turn it on in the event settings to let participants share posts and photos.' : 'The organizers haven’t opened a wall for this event.'}
        action={event.permissions.isOrganizer ? <ButtonLink to={`/app/events/${event.id}/settings`}>Event settings</ButtonLink> : undefined}
      />
    )
  }

  const views: { value: View; label: string; show: boolean }[] = [
    { value: 'ALL', label: 'Wall', show: true },
    { value: 'ANNOUNCEMENTS', label: 'Announcements', show: true },
    { value: 'ARCHIVED', label: 'Archived', show: event.permissions.isOrganizer },
    { value: 'REVIEW', label: info.openReports ? `Review (${info.openReports})` : 'Review', show: event.permissions.isOrganizer },
  ]

  return (
    <div className="mx-auto flex max-w-3xl flex-col gap-5">
      <div role="group" aria-label="Wall views" className="flex flex-wrap gap-2">
        {views
          .filter((v) => v.show)
          .map((v) => (
            <button
              key={v.value}
              type="button"
              aria-pressed={view === v.value}
              onClick={() => setView(v.value)}
              className={cn(
                'rounded-full border px-4 py-1.5 text-label transition-colors',
                view === v.value ? 'border-primary bg-primary-soft text-primary-ink' : 'border-border text-ink-muted hover:bg-surface-muted',
              )}
            >
              {v.label}
            </button>
          ))}
      </div>

      {info.readOnlyReason && (
        <Alert tone="info" title="Read-only">
          {info.readOnlyReason}
        </Alert>
      )}

      {view === 'REVIEW' ? (
        <ModerationPanel eventId={event.id} canModerate={info.canModerate} />
      ) : (
        <>
          {info.canPost && view !== 'ARCHIVED' && <PostComposer eventId={event.id} wall={info} />}
          {view === 'ALL' && info.pinned.length > 0 && (
            <section aria-labelledby="pinned-heading" className="flex flex-col gap-3">
              <h2 id="pinned-heading" className="inline-flex items-center gap-1.5 text-label font-semibold text-ink-muted">
                <Pin className="size-4" aria-hidden="true" />
                Pinned
              </h2>
              {info.pinned.map((post) => (
                <PostCard key={post.id} eventId={event.id} post={post} wall={info} now={now} onReport={setReporting} />
              ))}
            </section>
          )}
          <Feed eventId={event.id} filter={view} wall={info} now={now} onReport={setReporting} />
        </>
      )}

      <WallReportDialog eventId={event.id} target={reporting} onClose={() => setReporting(null)} />
    </div>
  )
}

function Feed({ eventId, filter, wall, now, onReport }: { eventId: string; filter: WallFilter; wall: WallInfo; now: number; onReport: (t: ReportTarget) => void }) {
  const feed = useFeed(eventId, filter)
  if (feed.isPending) return <SkeletonList rows={3} />
  if (feed.isError) return <ErrorState title="We couldn’t load the posts" error={feed.error} onRetry={() => void feed.refetch()} />
  const posts = feed.data.pages.flatMap((p) => p.items)
  if (posts.length === 0) {
    const empty = {
      ALL: { title: 'No posts yet', description: wall.canPost ? 'Be the first to share some Christmas cheer.' : 'Posts will appear here.' },
      ANNOUNCEMENTS: { title: 'No announcements', description: 'Announcements from the organizers will appear here.' },
      ARCHIVED: { title: 'Nothing archived', description: 'Archived announcements are kept here, hidden from participants.' },
    }[filter]
    return <EmptyState icon={<MessagesSquare aria-hidden="true" />} title={empty.title} description={empty.description} />
  }
  return (
    <section aria-label="Posts" className="flex flex-col gap-4">
      {posts.map((post) => (
        <PostCard key={post.id} eventId={eventId} post={post} wall={wall} now={now} onReport={onReport} />
      ))}
      {feed.hasNextPage && (
        <Button variant="outline" className="self-center" isLoading={feed.isFetchingNextPage} onClick={() => void feed.fetchNextPage()}>
          Load older posts
        </Button>
      )}
    </section>
  )
}
