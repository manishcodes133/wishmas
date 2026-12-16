import { cn } from '@/lib/cn'

const COLORS = ['fill-accent', 'fill-gold', 'fill-secondary', 'fill-gold', 'fill-accent']

/** A swag of twinkling fairy lights. Each bulb pulses out of phase; purely decorative. */
export function LightString({ className, bulbs = 14 }: { className?: string; bulbs?: number }) {
  const items = Array.from({ length: bulbs }, (_, i) => {
    const t = (i + 0.5) / bulbs
    // Quadratic dip so the wire sags between two anchor points.
    const x = t * 1000
    const y = 8 + Math.sin(t * Math.PI) * 26
    return { x, y, color: COLORS[i % COLORS.length], delay: (i * 0.37) % 3 }
  })
  return (
    <svg viewBox="0 0 1000 60" preserveAspectRatio="none" className={cn('pointer-events-none h-10 w-full sm:h-14', className)} aria-hidden="true">
      <path d={`M0 8 ${items.map((b) => `L${b.x} ${b.y}`).join(' ')} L1000 8`} className="fill-none stroke-border-strong" strokeWidth="1.5" vectorEffect="non-scaling-stroke" />
      {items.map((b, i) => (
        <g key={i} className="origin-center animate-twinkle" style={{ animationDelay: `${b.delay}s`, transformBox: 'fill-box', transformOrigin: 'center' }}>
          <circle cx={b.x} cy={b.y + 9} r="9" className={cn(b.color, 'opacity-25')} />
          <ellipse cx={b.x} cy={b.y + 8} rx="4.2" ry="6" className={b.color} />
        </g>
      ))}
    </svg>
  )
}
