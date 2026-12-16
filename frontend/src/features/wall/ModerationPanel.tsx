import { CheckCircle2, EyeOff, ImageIcon, RotateCcw, ShieldCheck, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { ConfirmDialog } from '@/components/overlay/ConfirmDialog'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { timeAgo } from '@/features/notifications/timeAgo'
import { useModerate, useModerationQueue, usePostImage } from './hooks'
import { reasonLabel } from './labels'
import type { ModerationAction, ModerationItem } from './types'

const actionDone: Record<ModerationAction, string> = {
  HIDE: 'Hidden from the wall',
  RESTORE: 'Restored to the wall',
  DISMISS: 'Reports dismissed',
  DELETE: 'Deleted',
}

/**
 * Organizer review queue: reported or hidden posts and comments. Reporters are never shown, and
 * anonymous content stays anonymous here too.
 */
export function ModerationPanel({ eventId, canModerate }: { eventId: string; canModerate: boolean }) {
  const toast = useToast()
  const queue = useModerationQueue(eventId, true)
  const moderate = useModerate(eventId)
  const [deleting, setDeleting] = useState<ModerationItem | null>(null)
  const [now] = useState(() => Date.now())

  const act = (item: ModerationItem, action: ModerationAction, onSuccess?: () => void) =>
    moderate.mutate(
      { item: { kind: item.kind, id: item.id }, action },
      {
        onSuccess: () => {
          toast.success(actionDone[action])
          onSuccess?.()
        },
        onError: (e) => toast.error('That didn’t work', describeAuthError(e)),
      },
    )

  if (queue.isPending) return <SkeletonList rows={3} />
  if (queue.isError) return <ErrorState title="We couldn’t load the review queue" error={queue.error} onRetry={() => void queue.refetch()} />
  if (queue.data.length === 0) {
    return <EmptyState icon={<ShieldCheck aria-hidden="true" />} title="Nothing to review" description="Reported and hidden posts and comments appear here." />
  }

  return (
    <div className="flex flex-col gap-3">
      <p className="text-helper text-ink-muted">
        Content reported by several people is hidden automatically until you review it. Reporters are never shown.
      </p>
      {queue.data.map((item) => (
        <Card key={`${item.kind}-${item.id}`} padding="md" className="flex flex-col gap-3">
          <div className="flex flex-wrap items-center gap-2">
            <Badge>{item.kind === 'POST' ? (item.postType === 'ANNOUNCEMENT' ? 'Announcement' : 'Post') : 'Comment'}</Badge>
            {item.hidden ? <Badge tone="warning">Hidden</Badge> : <Badge tone="success">Visible</Badge>}
            {item.openReports > 0 && <Badge tone="danger">{item.openReports === 1 ? '1 open report' : `${item.openReports} open reports`}</Badge>}
            <span className="text-caption text-ink-subtle">
              by {item.anonymous ? 'an anonymous participant' : (item.authorName ?? 'a participant')} · {timeAgo(item.createdAt, now)}
            </span>
          </div>
          {item.title && <p className="text-label font-semibold text-ink">{item.title}</p>}
          {item.body && <p className="line-clamp-6 text-body-sm break-words whitespace-pre-wrap text-ink">{item.body}</p>}
          {item.hasImage && <ModerationImage eventId={eventId} postId={item.postId} />}
          {item.reasons.length > 0 && (
            <ul className="flex flex-wrap gap-1.5" aria-label="Report reasons">
              {item.reasons.map((r) => (
                <li key={r.reason}>
                  <Badge tone="neutral">
                    {reasonLabel(r.reason)} × {r.count}
                  </Badge>
                </li>
              ))}
            </ul>
          )}
          {item.details.length > 0 && (
            <ul className="flex flex-col gap-1 border-l-2 border-border pl-3 text-helper text-ink-muted">
              {item.details.map((d, i) => (
                <li key={i} className="break-words whitespace-pre-wrap">
                  “{d}”
                </li>
              ))}
            </ul>
          )}
          {canModerate && (
            <div className="flex flex-wrap gap-2">
              {item.hidden ? (
                <Button size="sm" variant="secondary" leftIcon={<RotateCcw aria-hidden="true" />} disabled={moderate.isPending} onClick={() => act(item, 'RESTORE')}>
                  Restore
                </Button>
              ) : (
                <Button size="sm" variant="secondary" leftIcon={<EyeOff aria-hidden="true" />} disabled={moderate.isPending} onClick={() => act(item, 'HIDE')}>
                  Hide
                </Button>
              )}
              {item.openReports > 0 && (
                <Button size="sm" variant="ghost" leftIcon={<CheckCircle2 aria-hidden="true" />} disabled={moderate.isPending} onClick={() => act(item, 'DISMISS')}>
                  Dismiss reports
                </Button>
              )}
              <Button size="sm" variant="danger" leftIcon={<Trash2 aria-hidden="true" />} disabled={moderate.isPending} onClick={() => setDeleting(item)}>
                Delete
              </Button>
            </div>
          )}
        </Card>
      ))}

      <ConfirmDialog
        open={!!deleting}
        onClose={() => setDeleting(null)}
        tone="danger"
        title={deleting?.kind === 'COMMENT' ? 'Delete this comment?' : 'Delete this post?'}
        description="It is removed for everyone, with its reports. This can’t be undone."
        confirmLabel="Delete"
        isPending={moderate.isPending}
        onConfirm={() => deleting && act(deleting, 'DELETE', () => setDeleting(null))}
      />
    </div>
  )
}

function ModerationImage({ eventId, postId }: { eventId: string; postId: string }) {
  const [shown, setShown] = useState(false)
  const { src, isError } = usePostImage(eventId, postId, shown)
  if (!shown) {
    return (
      <Button size="sm" variant="outline" className="self-start" leftIcon={<ImageIcon aria-hidden="true" />} onClick={() => setShown(true)}>
        Show the photo
      </Button>
    )
  }
  if (isError) return <p className="text-helper text-ink-muted">The photo couldn’t be loaded.</p>
  return src ? (
    <img src={src} alt="Reported photo" className="max-h-72 self-start rounded-card object-contain" />
  ) : (
    <div className="h-40 w-60 animate-pulse rounded-card bg-surface-muted" aria-label="Loading photo" />
  )
}
