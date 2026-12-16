import { useEffect, useState } from 'react'
import { formatInZone } from '@/features/events/labels'
import { countdownParts } from './labels'

/**
 * A ticking countdown to the reveal. Only the visual digits tick; screen readers get the date and
 * a once-a-minute summary, so they are not flooded with announcements.
 */
export function Countdown({ target, timeZone, label }: { target: string; timeZone: string; label: string }) {
  const targetMs = new Date(target).getTime()
  const [now, setNow] = useState(() => Date.now())
  useEffect(() => {
    const id = window.setInterval(() => setNow(Date.now()), 1000)
    return () => window.clearInterval(id)
  }, [])
  const p = countdownParts(targetMs, now)
  const units = [
    { value: p.days, label: p.days === 1 ? 'day' : 'days' },
    { value: p.hours, label: p.hours === 1 ? 'hour' : 'hours' },
    { value: p.minutes, label: p.minutes === 1 ? 'minute' : 'minutes' },
    { value: p.seconds, label: p.seconds === 1 ? 'second' : 'seconds' },
  ]
  const summary = p.done ? 'Any moment now' : `${p.days} days, ${p.hours} hours and ${p.minutes} minutes to go`

  return (
    <div className="flex flex-col items-center gap-3 text-center">
      <p className="text-label text-ink-muted">{label}</p>
      <div role="timer" aria-hidden="true" className="flex gap-2 sm:gap-3">
        {units.map((u) => (
          <div key={u.label} className="flex w-16 flex-col items-center rounded-card border border-gold-300 bg-surface px-2 py-3 shadow-card sm:w-20">
            <span className="font-display text-heading tabular-nums text-primary">{String(u.value).padStart(2, '0')}</span>
            <span className="text-caption text-ink-muted">{u.label}</span>
          </div>
        ))}
      </div>
      <p className="sr-only" aria-live="polite">
        {summary}
      </p>
      <p className="text-body-sm text-ink-muted">{p.done ? 'Any moment now…' : formatInZone(target, timeZone)}</p>
    </div>
  )
}
