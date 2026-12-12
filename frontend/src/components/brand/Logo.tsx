import { Link } from 'react-router'
import { cn } from '@/lib/cn'

/** Wishmas mark: a gift box whose ribbon forms a subtle star. */
export function LogoMark({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 32 32" className={cn('size-8', className)} aria-hidden="true">
      <rect x="4" y="13" width="24" height="15" rx="3.5" className="fill-primary" />
      <rect x="2.5" y="9" width="27" height="6" rx="2.5" className="fill-secondary" />
      <rect x="14.25" y="9" width="3.5" height="19" className="fill-gold" />
      <path d="M16 9c-1.6-4.2-6.6-4.8-6.4-1.6.2 1.9 3.6 1.6 6.4 1.6Zm0 0c1.6-4.2 6.6-4.8 6.4-1.6-.2 1.9-3.6 1.6-6.4 1.6Z" className="fill-accent" />
    </svg>
  )
}

export function Logo({ to = '/', inverse, className }: { to?: string; inverse?: boolean; className?: string }) {
  return (
    <Link
      to={to}
      className={cn('inline-flex items-center gap-2 rounded-control focus-visible:outline-2 focus-visible:outline-focus', className)}
      aria-label="Wishmas home"
    >
      <LogoMark />
      <span className={cn('text-subheading font-bold tracking-tight', inverse ? 'text-ink-inverse' : 'text-primary')}>Wishmas</span>
    </Link>
  )
}
