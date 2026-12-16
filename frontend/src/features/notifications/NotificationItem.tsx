import { Bell, CalendarClock, Gift, Megaphone, MessagesSquare, PartyPopper, Shuffle, ShieldCheck, Sparkles, UserPlus, Users } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { cn } from '@/lib/cn'
import { timeAgo } from './timeAgo'
import type { AppNotification, NotificationCategory } from './types'

const icons: Record<NotificationCategory, ReactNode> = {
  ACCOUNT: <ShieldCheck aria-hidden="true" />,
  INVITATIONS: <UserPlus aria-hidden="true" />,
  REGISTRATION: <Users aria-hidden="true" />,
  REMINDERS: <CalendarClock aria-hidden="true" />,
  MATCHING: <Shuffle aria-hidden="true" />,
  CHAT: <MessagesSquare aria-hidden="true" />,
  GIFTS: <Gift aria-hidden="true" />,
  ANNOUNCEMENTS: <Megaphone aria-hidden="true" />,
  EVENT_UPDATES: <PartyPopper aria-hidden="true" />,
  ACTIVITIES: <Sparkles aria-hidden="true" />,
}

/** One notification row. Clicking opens its link (and marks it read via `onOpen`). */
export function NotificationItem({ notification, now, onOpen, compact }: { notification: AppNotification; now: number; onOpen: () => void; compact?: boolean }) {
  const content = (
    <>
      <span className={cn('mt-0.5 shrink-0 [&_svg]:size-5', notification.read ? 'text-ink-subtle' : 'text-primary')}>
        {icons[notification.category] ?? <Bell aria-hidden="true" />}
      </span>
      <span className="min-w-0 flex-1">
        <span className={cn('block text-label', notification.read ? 'text-ink-muted' : 'font-semibold text-ink')}>{notification.title}</span>
        {notification.body && <span className={cn('block text-helper text-ink-muted', compact && 'line-clamp-2')}>{notification.body}</span>}
        <time className="mt-0.5 block text-caption text-ink-subtle" dateTime={notification.createdAt}>
          {timeAgo(notification.createdAt, now)}
        </time>
      </span>
      {!notification.read && (
        <span className="mt-1.5 size-2 shrink-0 rounded-full bg-accent" aria-label="Unread">
          <span className="sr-only">Unread</span>
        </span>
      )}
    </>
  )
  const className = 'flex w-full items-start gap-3 rounded-control px-3 py-2.5 text-left transition-colors hover:bg-surface-muted focus-visible:outline-2 focus-visible:outline-focus'
  return notification.link ? (
    <Link to={notification.link} onClick={onOpen} className={className}>
      {content}
    </Link>
  ) : (
    <button type="button" onClick={onOpen} className={className}>
      {content}
    </button>
  )
}
