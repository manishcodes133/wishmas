import { Megaphone, X } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router'
import { buttonStyles } from '@/components/ui/buttonStyles'
import { useWall } from './hooks'

const storageKey = (eventId: string) => `wishmas.announcement.dismissed.${eventId}`

function dismissedId(eventId: string): string | null {
  try {
    return localStorage.getItem(storageKey(eventId))
  } catch {
    return null
  }
}

/**
 * The newest active announcement of an event, shown above event pages until dismissed (per
 * announcement, so the next one shows again). Renders nothing when the caller can't see the wall.
 */
export function AnnouncementBanner({ eventId, enabled, wallLink = true }: { eventId: string; enabled: boolean; wallLink?: boolean }) {
  const { data } = useWall(eventId, enabled)
  const [dismissed, setDismissed] = useState(() => dismissedId(eventId))
  const latest = data?.enabled ? data.latestAnnouncement : null
  if (!latest || dismissed === latest.id) return null

  const dismiss = () => {
    try {
      localStorage.setItem(storageKey(eventId), latest.id)
    } catch {
      // Storage unavailable: dismiss for this view only.
    }
    setDismissed(latest.id)
  }

  return (
    <section
      aria-label="Latest announcement"
      className="flex items-start gap-3 rounded-card border border-gold-300 bg-gold-soft p-4 text-gold-ink shadow-card"
    >
      <Megaphone className="mt-0.5 size-5 shrink-0" aria-hidden="true" />
      <div className="min-w-0 flex-1">
        <p className="text-label font-semibold">{latest.title}</p>
        {latest.body && <p className="mt-0.5 line-clamp-3 text-body-sm break-words whitespace-pre-wrap">{latest.body}</p>}
        <p className="mt-1 text-caption">
          {latest.author?.displayName ?? 'Organizers'}
          {wallLink && (
            <>
              {' · '}
              <Link to={`/app/events/${eventId}/wall`} className="font-medium underline">
                Open the Christmas Wall
              </Link>
            </>
          )}
        </p>
      </div>
      <button type="button" aria-label="Dismiss announcement" onClick={dismiss} className={buttonStyles({ variant: 'ghost', size: 'icon-sm' })}>
        <X className="size-4" aria-hidden="true" />
      </button>
    </section>
  )
}
