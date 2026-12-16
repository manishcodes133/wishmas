import { Archive, ArchiveRestore, Flag, Heart, ImageOff, Megaphone, MessageCircle, MoreHorizontal, Pencil, Pin, PinOff, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { useToast } from '@/components/feedback/useToast'
import { TextField } from '@/components/forms/TextField'
import { TextareaField } from '@/components/forms/TextareaField'
import { ConfirmDialog } from '@/components/overlay/ConfirmDialog'
import { DropdownMenu, type DropdownItem } from '@/components/overlay/DropdownMenu'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { buttonStyles } from '@/components/ui/buttonStyles'
import { Card } from '@/components/ui/Card'
import { cn } from '@/lib/cn'
import { describeAuthError } from '@/features/auth/errors'
import { timeAgo } from '@/features/notifications/timeAgo'
import { CommentSection } from './CommentSection'
import { useArchive, useDeletePost, useLike, usePin, usePostImage, useUpdatePost } from './hooks'
import { MAX_POST_LENGTH, MAX_TITLE_LENGTH, authorName } from './labels'
import type { WallInfo, WallPost } from './types'
import { AuthorAvatar } from './WallAuthor'
import type { ReportTarget } from './WallReportDialog'

/** One wall post: author (or "Anonymous"), text, optional photo, likes, comments and actions. */
export function PostCard({
  eventId,
  post,
  wall,
  now,
  onReport,
}: {
  eventId: string
  post: WallPost
  wall: WallInfo
  now: number
  onReport: (target: ReportTarget) => void
}) {
  const toast = useToast()
  const [editing, setEditing] = useState(false)
  const [confirmDelete, setConfirmDelete] = useState(false)
  const [showComments, setShowComments] = useState(false)
  const like = useLike(eventId)
  const pin = usePin(eventId)
  const archive = useArchive(eventId)
  const remove = useDeletePost(eventId)
  const announcement = post.type === 'ANNOUNCEMENT'
  const fail = (title: string) => (e: unknown) => toast.error(title, describeAuthError(e))

  const items: DropdownItem[] = []
  if (post.canEdit) items.push({ label: 'Edit', icon: <Pencil aria-hidden="true" />, onSelect: () => setEditing(true) })
  if (post.canManage && !post.archived) {
    items.push(
      post.pinned
        ? { label: 'Unpin', icon: <PinOff aria-hidden="true" />, onSelect: () => pin.mutate({ postId: post.id, pinned: false }, { onError: fail('Couldn’t unpin') }) }
        : { label: 'Pin to top', icon: <Pin aria-hidden="true" />, onSelect: () => pin.mutate({ postId: post.id, pinned: true }, { onError: fail('Couldn’t pin') }) },
    )
  }
  if (post.canManage) {
    items.push(
      post.archived
        ? {
            label: 'Restore from archive',
            icon: <ArchiveRestore aria-hidden="true" />,
            onSelect: () => archive.mutate({ postId: post.id, archived: false }, { onError: fail('Couldn’t restore') }),
          }
        : {
            label: 'Archive',
            icon: <Archive aria-hidden="true" />,
            onSelect: () =>
              archive.mutate({ postId: post.id, archived: true }, { onSuccess: () => toast.success('Announcement archived'), onError: fail('Couldn’t archive') }),
          },
    )
  }
  if (!post.mine) items.push({ label: 'Report', icon: <Flag aria-hidden="true" />, onSelect: () => onReport({ kind: 'POST', id: post.id, preview: post.title ?? post.body }) })
  if (post.canDelete) {
    if (items.length) items.push({ type: 'separator' })
    items.push({ label: 'Delete', icon: <Trash2 aria-hidden="true" />, tone: 'danger', onSelect: () => setConfirmDelete(true) })
  }

  return (
    <Card padding="none" className={cn('overflow-hidden', announcement && 'border-gold-300 ring-1 ring-gold-200')}>
      <article aria-labelledby={`post-${post.id}`} className="flex flex-col gap-3 p-4 sm:p-5">
        <header className="flex items-start gap-3">
          <AuthorAvatar author={post.author} />
          <div className="min-w-0 flex-1">
            <p id={`post-${post.id}`} className="text-label font-semibold text-ink">
              {authorName(post.author)}
              {post.mine && <span className="font-normal text-ink-subtle"> · you</span>}
            </p>
            <p className="text-caption text-ink-subtle">
              <time dateTime={post.createdAt}>{timeAgo(post.createdAt, now)}</time>
              {post.editedAt && ' · edited'}
            </p>
          </div>
          <div className="flex items-center gap-1.5">
            {announcement && (
              <Badge tone="gold">
                <Megaphone className="size-3.5" aria-hidden="true" />
                Announcement
              </Badge>
            )}
            {post.pinned && (
              <Badge tone="primary">
                <Pin className="size-3.5" aria-hidden="true" />
                Pinned
              </Badge>
            )}
            {post.archived && <Badge>Archived</Badge>}
            {items.length > 0 && (
              <DropdownMenu
                items={items}
                trigger={(props) => (
                  <button type="button" aria-label="Post actions" className={buttonStyles({ variant: 'ghost', size: 'icon-sm' })} {...props}>
                    <MoreHorizontal className="size-5" aria-hidden="true" />
                  </button>
                )}
              />
            )}
          </div>
        </header>

        {editing ? (
          <EditPost eventId={eventId} post={post} onDone={() => setEditing(false)} />
        ) : (
          <>
            {post.title && <h3 className="text-subheading text-ink">{post.title}</h3>}
            {post.body && <p className="text-body-sm break-words whitespace-pre-wrap text-ink">{post.body}</p>}
          </>
        )}

        {post.image && <PostImage eventId={eventId} post={post} />}

        <div className="flex items-center gap-1 border-t border-border pt-2">
          <Button
            variant="ghost"
            size="sm"
            aria-pressed={post.likedByMe}
            disabled={!wall.canPost || like.isPending}
            leftIcon={<Heart aria-hidden="true" className={cn(post.likedByMe && 'fill-primary text-primary')} />}
            onClick={() => like.mutate({ postId: post.id, liked: !post.likedByMe }, { onError: fail('Couldn’t update your like') })}
          >
            {post.likeCount}
            <span className="sr-only">{post.likeCount === 1 ? ' like' : ' likes'}</span>
          </Button>
          <Button
            variant="ghost"
            size="sm"
            aria-expanded={showComments}
            leftIcon={<MessageCircle aria-hidden="true" />}
            onClick={() => setShowComments(!showComments)}
          >
            {post.commentCount}
            <span className="sr-only">{post.commentCount === 1 ? ' comment' : ' comments'}</span>
          </Button>
        </div>

        {showComments && <CommentSection eventId={eventId} postId={post.id} wall={wall} now={now} onReport={onReport} />}
      </article>

      <ConfirmDialog
        open={confirmDelete}
        onClose={() => setConfirmDelete(false)}
        tone="danger"
        title={announcement ? 'Delete this announcement?' : 'Delete this post?'}
        description="Its comments, likes and photo are deleted too. This can’t be undone."
        confirmLabel="Delete"
        isPending={remove.isPending}
        onConfirm={() =>
          remove.mutate(post.id, {
            onSuccess: () => {
              setConfirmDelete(false)
              toast.success('Deleted')
            },
            onError: fail('Couldn’t delete'),
          })
        }
      />
    </Card>
  )
}

function PostImage({ eventId, post }: { eventId: string; post: WallPost }) {
  const { src, isError } = usePostImage(eventId, post.id, true)
  const ratio = post.image ? `${post.image.width} / ${post.image.height}` : undefined
  if (isError) {
    return (
      <div className="flex items-center gap-2 rounded-card bg-surface-muted p-4 text-helper text-ink-muted">
        <ImageOff className="size-4" aria-hidden="true" />
        The photo couldn’t be loaded.
      </div>
    )
  }
  return (
    <div className="overflow-hidden rounded-card bg-surface-muted" style={{ aspectRatio: ratio, maxHeight: '32rem' }}>
      {src ? (
        <img src={src} alt={post.body ? `Photo: ${post.body.slice(0, 120)}` : 'Photo shared on the wall'} className="size-full object-contain" />
      ) : (
        <div className="size-full animate-pulse" aria-label="Loading photo" />
      )}
    </div>
  )
}

function EditPost({ eventId, post, onDone }: { eventId: string; post: WallPost; onDone: () => void }) {
  const toast = useToast()
  const update = useUpdatePost(eventId)
  const announcement = post.type === 'ANNOUNCEMENT'
  const [title, setTitle] = useState(post.title ?? '')
  const [body, setBody] = useState(post.body)
  const invalid = (announcement && !title.trim()) || (post.type === 'TEXT' && !body.trim())

  return (
    <form
      className="flex flex-col gap-2"
      onSubmit={(e) => {
        e.preventDefault()
        update.mutate(
          { postId: post.id, title: announcement ? title.trim() : null, body: body.trim() },
          {
            onSuccess: () => {
              toast.success('Saved')
              onDone()
            },
          },
        )
      }}
    >
      {update.isError && (
        <Alert tone="danger" title="Your changes weren’t saved">
          {describeAuthError(update.error)}
        </Alert>
      )}
      {announcement && <TextField label="Title" maxLength={MAX_TITLE_LENGTH} value={title} onChange={(e) => setTitle(e.target.value)} />}
      <TextareaField label="Text" hideLabel rows={4} maxLength={MAX_POST_LENGTH} showCount value={body} onChange={(e) => setBody(e.target.value)} />
      <div className="flex justify-end gap-2">
        <Button type="button" variant="ghost" size="sm" onClick={onDone} disabled={update.isPending}>
          Cancel
        </Button>
        <Button type="submit" size="sm" disabled={invalid} isLoading={update.isPending}>
          Save
        </Button>
      </div>
    </form>
  )
}
