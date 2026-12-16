import { Bell } from 'lucide-react'
import { useEffect, useId, useRef, useState } from 'react'
import { Link } from 'react-router'
import { Skeleton } from '@/components/feedback/Skeleton'
import { buttonStyles } from '@/components/ui/buttonStyles'
import { cn } from '@/lib/cn'
import { useMarkAllRead, useMarkRead, useNotifications, useUnreadNotifications } from './hooks'
import { NotificationItem } from './NotificationItem'

/** Header bell with unread badge and a dropdown of the latest notifications. */
export function NotificationBell({ centerTo }: { centerTo: string }) {
  const [open, setOpen] = useState(false)
  const [now, setNow] = useState(0)
  const panelId = useId()
  const root = useRef<HTMLDivElement>(null)
  const unread = useUnreadNotifications(true)
  const latest = useNotifications(false, 0, 6)
  const markRead = useMarkRead()
  const markAll = useMarkAllRead()
  const count = unread.data ?? 0

  useEffect(() => {
    if (!open) return
    const onPointer = (e: PointerEvent) => {
      if (root.current && !root.current.contains(e.target as Node)) setOpen(false)
    }
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setOpen(false)
    }
    document.addEventListener('pointerdown', onPointer)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('pointerdown', onPointer)
      document.removeEventListener('keydown', onKey)
    }
  }, [open])

  return (
    <div ref={root} className="relative">
      <button
        type="button"
        aria-label={count ? `Notifications, ${count} unread` : 'Notifications'}
        aria-expanded={open}
        aria-controls={panelId}
        onClick={() => {
          if (!open) {
            setNow(Date.now())
            void latest.refetch()
          }
          setOpen(!open)
        }}
        className={cn(buttonStyles({ variant: 'ghost', size: 'icon' }), 'relative')}
      >
        <Bell className="size-5" aria-hidden="true" />
        {count > 0 && (
          <span
            aria-hidden="true"
            className="absolute right-2 top-2 flex min-w-4.5 items-center justify-center rounded-full bg-accent px-1 text-caption leading-4.5 text-white ring-2 ring-surface"
          >
            {count > 9 ? '9+' : count}
          </span>
        )}
      </button>
      {open && (
        <div
          id={panelId}
          role="dialog"
          aria-label="Notifications"
          className="absolute right-0 z-40 mt-2 w-[min(24rem,calc(100vw-2rem))] overflow-hidden rounded-card border border-border bg-surface shadow-raised"
        >
          <div className="flex items-center justify-between border-b border-border px-4 py-3">
            <p className="text-label font-semibold text-ink">Notifications</p>
            <button
              type="button"
              disabled={count === 0 || markAll.isPending}
              onClick={() => markAll.mutate()}
              className="text-helper text-primary hover:underline disabled:cursor-not-allowed disabled:text-ink-subtle disabled:no-underline"
            >
              Mark all as read
            </button>
          </div>
          <div className="max-h-96 overflow-y-auto p-1">
            {latest.isPending ? (
              <div className="flex flex-col gap-2 p-3" aria-busy="true">
                <Skeleton className="h-12 w-full" />
                <Skeleton className="h-12 w-full" />
              </div>
            ) : latest.isError ? (
              <p className="p-4 text-body-sm text-ink-muted">Notifications couldn’t be loaded.</p>
            ) : latest.data.items.length === 0 ? (
              <p className="p-4 text-body-sm text-ink-muted">You’re all caught up.</p>
            ) : (
              latest.data.items.map((n) => (
                <NotificationItem
                  key={n.id}
                  notification={n}
                  now={now}
                  compact
                  onOpen={() => {
                    if (!n.read) markRead.mutate(n.id)
                    setOpen(false)
                  }}
                />
              ))
            )}
          </div>
          <div className="flex justify-between border-t border-border px-4 py-2.5 text-helper">
            <Link to={centerTo} onClick={() => setOpen(false)} className="text-primary hover:underline">
              See all
            </Link>
            <Link to={`${centerTo}/settings`} onClick={() => setOpen(false)} className="text-ink-muted hover:text-ink hover:underline">
              Settings
            </Link>
          </div>
        </div>
      )}
    </div>
  )
}
