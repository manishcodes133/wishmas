import { cn } from '@/lib/cn'

/**
 * Static decorative layer (snowflakes, a few gold sparkles) for hero and highlight areas.
 * Pure SVG, no animation, aria-hidden: festive without costing performance or attention.
 */
export function FestiveBackdrop({ className, tone = 'light' }: { className?: string; tone?: 'light' | 'dark' }) {
  const flake = tone === 'light' ? 'stroke-green-200' : 'stroke-green-600'
  const flakes = [
    { x: 6, y: 18, s: 1 },
    { x: 18, y: 72, s: 0.7 },
    { x: 34, y: 10, s: 0.55 },
    { x: 66, y: 14, s: 0.8 },
    { x: 84, y: 30, s: 1.1 },
    { x: 92, y: 78, s: 0.65 },
    { x: 52, y: 88, s: 0.5 },
  ]
  const sparkles = [
    { x: 12, y: 40 },
    { x: 78, y: 8 },
    { x: 96, y: 52 },
    { x: 40, y: 94 },
  ]
  return (
    <svg className={cn('pointer-events-none absolute inset-0 size-full', className)} aria-hidden="true">
      {flakes.map((f, i) => (
        <svg key={i} x={`${f.x}%`} y={`${f.y}%`} overflow="visible">
          <g transform={`scale(${f.s})`} className={cn(flake, 'fill-none')} strokeWidth="1.5" strokeLinecap="round">
            <path d="M0 -12V12M-10.4 -6l20.8 12M-10.4 6l20.8 -12" />
            <path d="M-3 -9l3 3 3-3M-3 9l3-3 3 3" />
          </g>
        </svg>
      ))}
      {sparkles.map((s, i) => (
        <svg key={i} x={`${s.x}%`} y={`${s.y}%`} overflow="visible">
          <path d="M0 -6C.8 -1.6 1.6 -.8 6 0 1.6 .8 .8 1.6 0 6-.8 1.6-1.6 .8-6 0-1.6-.8-.8-1.6 0-6Z" className="fill-gold-300" />
        </svg>
      ))}
    </svg>
  )
}

/** Thin red-gold-green ribbon used as a section divider or card accent. */
export function RibbonDivider({ className }: { className?: string }) {
  return (
    <div className={cn('flex h-1 w-full overflow-hidden rounded-full', className)} aria-hidden="true">
      <span className="flex-1 bg-primary" />
      <span className="w-12 bg-gold" />
      <span className="flex-1 bg-accent" />
    </div>
  )
}
