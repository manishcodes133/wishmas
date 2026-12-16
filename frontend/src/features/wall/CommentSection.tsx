import { Flag, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { Skeleton } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { Checkbox } from '@/components/forms/Checkbox'
import { TextareaField } from '@/components/forms/TextareaField'
import { Button } from '@/components/ui/Button'
import { describeAuthError } from '@/features/auth/errors'
import { timeAgo } from '@/features/notifications/timeAgo'
import { useAddComment, useComments, useDeleteComment } from './hooks'
import { MAX_COMMENT_LENGTH, authorName } from './labels'
import type { WallInfo } from './types'
import { AuthorAvatar } from './WallAuthor'
import type { ReportTarget } from './WallReportDialog'

/** Comments under one post, oldest first, with "load more" and a reply box. */
export function CommentSection({
  eventId,
  postId,
  wall,
  now,
  onReport,
}: {
  eventId: string
  postId: string
  wall: WallInfo
  now: number
  onReport: (target: ReportTarget) => void
}) {
  const toast = useToast()
  const comments = useComments(eventId, postId, true)
  const add = useAddComment(eventId, postId)
  const remove = useDeleteComment(eventId)
  const [body, setBody] = useState('')
  const [anonymous, setAnonymous] = useState(false)
  const items = comments.data?.pages.flatMap((p) => p.items) ?? []

  const submit = () => {
    const text = body.trim()
    if (!text) return
    add.mutate(
      { body: text, anonymous: wall.canPostAnonymously && anonymous },
      {
        onSuccess: () => setBody(''),
      },
    )
  }

  return (
    <div className="flex flex-col gap-3 border-t border-border pt-3">
      {comments.isPending ? (
        <Skeleton className="h-12 w-full" />
      ) : comments.isError ? (
        <p className="text-helper text-danger">Comments couldn’t be loaded.</p>
      ) : (
        <>
          {items.length === 0 && <p className="text-helper text-ink-muted">No comments yet.</p>}
          <ul className="flex flex-col gap-3">
            {items.map((c) => (
              <li key={c.id} className="flex gap-2.5">
                <AuthorAvatar author={c.author} size="sm" />
                <div className="min-w-0 flex-1 rounded-card bg-surface-muted px-3 py-2">
                  <div className="flex flex-wrap items-baseline gap-x-2">
                    <span className="text-label font-semibold text-ink">{authorName(c.author)}</span>
                    <time className="text-caption text-ink-subtle" dateTime={c.createdAt}>
                      {timeAgo(c.createdAt, now)}
                    </time>
                    {c.mine && <span className="text-caption text-ink-subtle">· you</span>}
                  </div>
                  <p className="mt-0.5 text-body-sm break-words whitespace-pre-wrap text-ink">{c.body}</p>
                  <div className="mt-1 flex gap-3">
                    {c.canDelete && (
                      <button
                        type="button"
                        className="inline-flex items-center gap-1 text-caption text-ink-muted hover:text-danger"
                        disabled={remove.isPending}
                        onClick={() => remove.mutate(c.id, { onError: (e) => toast.error('Couldn’t delete the comment', describeAuthError(e)) })}
                      >
                        <Trash2 className="size-3.5" aria-hidden="true" />
                        Delete
                      </button>
                    )}
                    {!c.mine && (
                      <button
                        type="button"
                        className="inline-flex items-center gap-1 text-caption text-ink-muted hover:text-ink"
                        onClick={() => onReport({ kind: 'COMMENT', id: c.id, preview: c.body })}
                      >
                        <Flag className="size-3.5" aria-hidden="true" />
                        Report
                      </button>
                    )}
                  </div>
                </div>
              </li>
            ))}
          </ul>
          {comments.hasNextPage && (
            <Button variant="ghost" size="sm" className="self-start" isLoading={comments.isFetchingNextPage} onClick={() => void comments.fetchNextPage()}>
              Show more comments
            </Button>
          )}
        </>
      )}

      {wall.canPost && (
        <form
          className="flex flex-col gap-2"
          onSubmit={(e) => {
            e.preventDefault()
            submit()
          }}
        >
          {add.isError && (
            <Alert tone="danger" title="Your comment wasn’t posted">
              {describeAuthError(add.error)}
            </Alert>
          )}
          <TextareaField
            label="Write a comment"
            hideLabel
            placeholder="Write a comment…"
            rows={2}
            maxLength={MAX_COMMENT_LENGTH}
            value={body}
            onChange={(e) => setBody(e.target.value)}
          />
          <div className="flex flex-wrap items-center justify-between gap-2">
            {wall.canPostAnonymously ? (
              <Checkbox label="Comment anonymously" checked={anonymous} onChange={(e) => setAnonymous(e.target.checked)} />
            ) : (
              <span />
            )}
            <Button type="submit" size="sm" disabled={!body.trim()} isLoading={add.isPending}>
              Comment
            </Button>
          </div>
        </form>
      )}
    </div>
  )
}
