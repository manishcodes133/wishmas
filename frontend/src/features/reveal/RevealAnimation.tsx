import { useEffect, useState } from 'react'

const sparkles = [
  { x: '-90px', y: '-70px', delay: '0ms' },
  { x: '80px', y: '-80px', delay: '80ms' },
  { x: '-50px', y: '-110px', delay: '160ms' },
  { x: '40px', y: '-120px', delay: '40ms' },
  { x: '-110px', y: '-20px', delay: '120ms' },
  { x: '105px', y: '-25px', delay: '200ms' },
]

/**
 * A short gift-opening moment (about 1.2 s) before the giver is shown. It never blocks: a button
 * skips it, and with reduced motion the global rule shortens it to an instant.
 */
export function RevealAnimation({ onDone }: { onDone: () => void }) {
  const [opening, setOpening] = useState(false)

  useEffect(() => {
    const start = window.setTimeout(() => setOpening(true), 250)
    const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches
    const done = window.setTimeout(onDone, reduced ? 300 : 1500)
    return () => {
      window.clearTimeout(start)
      window.clearTimeout(done)
    }
  }, [onDone])

  return (
    <div className="flex flex-col items-center gap-6 py-10" aria-live="polite">
      <p className="sr-only">Opening your reveal…</p>
      <div className="relative size-40" aria-hidden="true">
        {opening &&
          sparkles.map((s, i) => (
            <span
              key={i}
              className="absolute left-1/2 top-10 size-3 animate-sparkle-burst rounded-full bg-gold shadow-glow-gold"
              style={{ ['--burst-x' as string]: s.x, ['--burst-y' as string]: s.y, animationDelay: s.delay }}
            />
          ))}
        {/* Lid */}
        <div className={`absolute left-2 right-2 top-8 h-8 rounded-control bg-primary shadow-raised ${opening ? 'animate-lid-open' : ''}`}>
          <div className="absolute inset-y-0 left-1/2 w-5 -translate-x-1/2 bg-gold" />
        </div>
        {/* Box */}
        <div className="absolute bottom-0 left-4 right-4 top-16 rounded-b-card bg-primary shadow-raised">
          <div className="absolute inset-y-0 left-1/2 w-5 -translate-x-1/2 bg-gold" />
        </div>
      </div>
      <button type="button" onClick={onDone} className="text-label text-ink-muted underline-offset-4 hover:underline">
        Skip animation
      </button>
    </div>
  )
}
