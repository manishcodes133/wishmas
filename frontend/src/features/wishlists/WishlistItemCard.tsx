import { ArrowDown, ArrowUp, ExternalLink, Pencil, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { formatPrice, priorityLabels, priorityTones } from './labels'
import type { WishlistItem } from './types'

function hostOf(url: string): string {
  try {
    return new URL(url).hostname.replace(/^www\./, '')
  } catch {
    return url
  }
}

/**
 * One wishlist item. Product links open in a new tab without referrer or opener, and are labelled as
 * external references: Wishmas does not check prices or availability.
 */
export function WishlistItemCard({
  item,
  onEdit,
  onDelete,
  onMove,
  canMoveUp,
  canMoveDown,
}: {
  item: WishlistItem
  onEdit?: () => void
  onDelete?: () => void
  onMove?: (direction: -1 | 1) => void
  canMoveUp?: boolean
  canMoveDown?: boolean
}) {
  const [imageFailed, setImageFailed] = useState(false)
  const price = formatPrice(item.estimatedPrice, item.currency)
  return (
    <Card padding="none" className="flex flex-col overflow-hidden sm:flex-row">
      {item.imageUrl && !imageFailed && (
        <img
          src={item.imageUrl}
          alt=""
          loading="lazy"
          referrerPolicy="no-referrer"
          onError={() => setImageFailed(true)}
          className="h-40 w-full object-cover sm:h-auto sm:w-36"
        />
      )}
      <div className="flex min-w-0 flex-1 flex-col gap-2 p-4">
        <div className="flex flex-wrap items-center gap-2">
          <Badge size="sm" tone={priorityTones[item.priority]}>
            {priorityLabels[item.priority]}
          </Badge>
          {item.category && <Badge size="sm">{item.category}</Badge>}
          {item.status === 'PURCHASED' && (
            <Badge size="sm" tone="success">
              Already have it
            </Badge>
          )}
        </div>
        <h3 className="break-words text-subheading text-ink">{item.productName}</h3>
        {item.description && <p className="whitespace-pre-line break-words text-body-sm text-ink-muted">{item.description}</p>}
        <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-body-sm">
          {price && <span className="text-ink">About {price}</span>}
          {item.productUrl && (
            <a
              href={item.productUrl}
              target="_blank"
              rel="noopener noreferrer nofollow"
              referrerPolicy="no-referrer"
              className="inline-flex items-center gap-1 text-primary underline-offset-2 hover:underline focus-visible:outline-2 focus-visible:outline-focus"
            >
              {hostOf(item.productUrl)}
              <ExternalLink className="size-3.5" aria-hidden="true" />
              <span className="sr-only">(opens an external shop in a new tab)</span>
            </a>
          )}
        </div>
        {item.notes && <p className="text-helper italic text-ink-muted">{item.notes}</p>}
      </div>
      {(onEdit || onDelete || onMove) && (
        <div className="flex items-center gap-1 border-t border-border p-2 sm:flex-col sm:border-l sm:border-t-0">
          {onMove && (
            <>
              <Button size="icon-sm" variant="ghost" aria-label={`Move ${item.productName} up`} disabled={!canMoveUp} onClick={() => onMove(-1)}>
                <ArrowUp className="size-4" aria-hidden="true" />
              </Button>
              <Button size="icon-sm" variant="ghost" aria-label={`Move ${item.productName} down`} disabled={!canMoveDown} onClick={() => onMove(1)}>
                <ArrowDown className="size-4" aria-hidden="true" />
              </Button>
            </>
          )}
          {onEdit && (
            <Button size="icon-sm" variant="ghost" aria-label={`Edit ${item.productName}`} onClick={onEdit}>
              <Pencil className="size-4" aria-hidden="true" />
            </Button>
          )}
          {onDelete && (
            <Button size="icon-sm" variant="ghost" aria-label={`Delete ${item.productName}`} onClick={onDelete}>
              <Trash2 className="size-4" aria-hidden="true" />
            </Button>
          )}
        </div>
      )}
    </Card>
  )
}
