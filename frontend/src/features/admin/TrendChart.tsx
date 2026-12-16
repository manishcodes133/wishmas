import { useState } from 'react'
import { cn } from '@/lib/cn'
import type { DayPoint } from './types'

export type TrendMetric = Exclude<keyof DayPoint, 'day'>

const dayLabel = new Intl.DateTimeFormat(undefined, { month: 'short', day: 'numeric', timeZone: 'UTC' })

/**
 * One metric per day as thin bars in a single hue (no legend needed for one series). Every bar
 * has a hover/focus tooltip; the same numbers are available as a table for screen readers and print.
 */
export function TrendChart({ points, metric, label }: { points: DayPoint[]; metric: TrendMetric; label: string }) {
  const [active, setActive] = useState<number | null>(null)
  const [asTable, setAsTable] = useState(false)
  const max = Math.max(1, ...points.map((p) => p[metric]))
  const total = points.reduce((sum, p) => sum + p[metric], 0)
  const current = active === null ? null : points[active]

  return (
    <div className="flex flex-col gap-3">
      <div className="flex items-baseline justify-between gap-3">
        <p className="text-body-sm text-ink-muted">
          <span className="font-display text-subheading tabular-nums text-ink">{total}</span> in {points.length} days
        </p>
        <button type="button" className="text-label text-primary underline-offset-4 hover:underline" aria-pressed={asTable} onClick={() => setAsTable((v) => !v)}>
          {asTable ? 'Show chart' : 'Show table'}
        </button>
      </div>
      {asTable ? (
        <div className="max-h-72 overflow-y-auto rounded-control border border-border">
          <table className="w-full text-body-sm">
            <caption className="sr-only">{label} per day</caption>
            <thead className="sticky top-0 bg-surface-muted text-left">
              <tr>
                <th scope="col" className="px-3 py-2 font-medium">Day</th>
                <th scope="col" className="px-3 py-2 text-right font-medium">{label}</th>
              </tr>
            </thead>
            <tbody>
              {points.map((p) => (
                <tr key={p.day} className="border-t border-border">
                  <td className="px-3 py-1.5">{dayLabel.format(new Date(p.day))}</td>
                  <td className="px-3 py-1.5 text-right tabular-nums">{p[metric]}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : (
        <figure aria-label={`${label} per day, ${total} in total`} className="relative">
          <div className="flex h-44 items-end gap-0.5 border-b border-border" onMouseLeave={() => setActive(null)}>
            {points.map((p, i) => {
              const height = (p[metric] / max) * 100
              return (
                <button
                  key={p.day}
                  type="button"
                  aria-label={`${dayLabel.format(new Date(p.day))}: ${p[metric]}`}
                  onMouseEnter={() => setActive(i)}
                  onFocus={() => setActive(i)}
                  onBlur={() => setActive(null)}
                  className="group flex h-full flex-1 items-end focus-visible:outline-2 focus-visible:outline-focus"
                >
                  <span
                    className={cn('block w-full rounded-t-[4px] bg-primary transition-opacity', active !== null && active !== i && 'opacity-50')}
                    style={{ height: p[metric] === 0 ? 0 : `max(${height}%, 2px)` }}
                  />
                </button>
              )
            })}
          </div>
          {current && (
            <div role="status" className="pointer-events-none absolute right-0 top-0 rounded-control border border-border bg-surface px-3 py-1.5 text-caption shadow-raised">
              <span className="text-ink-muted">{dayLabel.format(new Date(current.day))}</span>{' '}
              <span className="font-semibold tabular-nums text-ink">{current[metric]}</span>
            </div>
          )}
          <div className="mt-1 flex justify-between text-caption text-ink-muted" aria-hidden="true">
            <span>{points[0] && dayLabel.format(new Date(points[0].day))}</span>
            <span>{points.at(-1) && dayLabel.format(new Date(points.at(-1)!.day))}</span>
          </div>
        </figure>
      )}
    </div>
  )
}
