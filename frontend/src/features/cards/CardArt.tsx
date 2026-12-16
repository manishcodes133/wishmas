import { cn } from '@/lib/cn'
import { cardDesigns } from './designs'

/**
 * A greeting card rendered from its template key: a fixed festive design plus the plain-text message
 * (never HTML). Unknown keys fall back to the first design.
 */
export function CardArt({ template, message, signature, compact, className }: { template: string; message: string; signature?: string; compact?: boolean; className?: string }) {
  const design = cardDesigns[template] ?? Object.values(cardDesigns)[0]!
  return (
    <figure
      className={cn('relative flex flex-col overflow-hidden rounded-card shadow-card', compact ? 'aspect-[4/5] p-3' : 'aspect-[4/5] p-6 sm:p-8', className)}
      style={{ background: design.background, color: design.ink }}
    >
      <div aria-hidden="true" className={cn('pointer-events-none absolute select-none opacity-20', compact ? '-right-3 -top-3 text-6xl' : '-right-6 -top-6 text-9xl')}>
        {design.emoji}
      </div>
      <p className={cn('font-display font-semibold tracking-wide', compact ? 'text-label' : 'text-heading')}>{design.greeting}</p>
      <span aria-hidden="true" className={cn('mt-1', compact ? 'text-2xl' : 'text-5xl')}>
        {design.emoji}
      </span>
      <figcaption
        className={cn(
          'mt-auto rounded-control bg-white/90 text-neutral-900 shadow-sm',
          compact ? 'line-clamp-4 p-2 text-caption' : 'max-h-[55%] overflow-y-auto p-4 text-body',
        )}
      >
        <span className="break-words whitespace-pre-wrap">{message || 'Your message will appear here.'}</span>
        {signature && !compact && <span className="mt-3 block text-right text-body-sm italic">— {signature}</span>}
      </figcaption>
    </figure>
  )
}
