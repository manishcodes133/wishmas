import { BellOff, CheckCheck, Settings } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { PageHeader } from '@/components/layout/PageHeader'
import { Pagination } from '@/components/navigation/Pagination'
import { Button } from '@/components/ui/Button'
import { buttonStyles } from '@/components/ui/buttonStyles'
import { Card } from '@/components/ui/Card'
import { cn } from '@/lib/cn'
import { useMarkAllRead, useMarkRead, useNotifications, useUnreadNotifications } from './hooks'
import { NotificationItem } from './NotificationItem'

const PAGE_SIZE = 20

/** Notification center: every in-app notification, newest first, with an unread filter. */
export function NotificationsPage() {
  const [unreadOnly, setUnreadOnly] = useState(false)
  const [page, setPage] = useState(0)
  const [now] = useState(() => Date.now())
  const list = useNotifications(unreadOnly, page, PAGE_SIZE)
  const unread = useUnreadNotifications(true)
  const markRead = useMarkRead()
  const markAll = useMarkAllRead()
  const toast = useToast()
  const unreadCount = unread.data ?? 0

  const filter = (value: boolean) => {
    setUnreadOnly(value)
    setPage(0)
  }

  return (
    <div className="flex flex-col gap-6">
      <PageHeader
        title="Notifications"
        description="Invitations, reminders, matching, chat and gift updates for your events."
        actions={
          <>
            <Link to="/app/notifications/settings" className={buttonStyles({ variant: 'outline' })}>
              <Settings className="size-4" aria-hidden="true" />
              Settings
            </Link>
            <Button
              variant="secondary"
              leftIcon={<CheckCheck aria-hidden="true" />}
              disabled={unreadCount === 0}
              isLoading={markAll.isPending}
              onClick={() =>
                markAll.mutate(undefined, {
                  onSuccess: () => toast.success('All notifications marked as read'),
                  onError: () => toast.error('Couldn’t mark notifications as read'),
                })
              }
            >
              Mark all as read
            </Button>
          </>
        }
      />

      <div role="group" aria-label="Filter notifications" className="flex gap-2">
        {[
          { value: false, label: 'All' },
          { value: true, label: `Unread${unreadCount ? ` (${unreadCount})` : ''}` },
        ].map((option) => (
          <button
            key={option.label}
            type="button"
            aria-pressed={unreadOnly === option.value}
            onClick={() => filter(option.value)}
            className={cn(
              'rounded-full border px-4 py-1.5 text-label transition-colors',
              unreadOnly === option.value ? 'border-primary bg-primary-soft text-primary-ink' : 'border-border text-ink-muted hover:bg-surface-muted',
            )}
          >
            {option.label}
          </button>
        ))}
      </div>

      {list.isPending ? (
        <SkeletonList rows={5} />
      ) : list.isError ? (
        <ErrorState title="We couldn’t load your notifications" error={list.error} onRetry={() => void list.refetch()} />
      ) : list.data.items.length === 0 ? (
        <EmptyState
          icon={<BellOff aria-hidden="true" />}
          title={unreadOnly ? 'No unread notifications' : 'No notifications yet'}
          description={unreadOnly ? 'You’re all caught up.' : 'Updates about your events will appear here.'}
        />
      ) : (
        <>
          <Card padding="sm">
            <ul className="flex flex-col divide-y divide-border">
              {list.data.items.map((n) => (
                <li key={n.id}>
                  <NotificationItem notification={n} now={now} onOpen={() => !n.read && markRead.mutate(n.id)} />
                </li>
              ))}
            </ul>
          </Card>
          {list.data.totalPages > 1 && (
            <Pagination
              page={page}
              totalPages={list.data.totalPages}
              totalItems={list.data.totalItems}
              pageSize={PAGE_SIZE}
              onPageChange={setPage}
              label="Notification pages"
            />
          )}
        </>
      )}
    </div>
  )
}
