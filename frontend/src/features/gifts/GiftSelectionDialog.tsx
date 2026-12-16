import { ExternalLink } from 'lucide-react'
import { Dialog } from '@/components/overlay/Dialog'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { formatPrice, priorityLabels, priorityTones } from '@/features/wishlists/labels'
import { isSafeLink } from '@/features/wishlists/schema'
import type { RecipientWishlist, WishlistItem } from '@/features/wishlists/types'

/** Pick an item from the recipient's wishlist; its details pre-fill the gift form. */
export function GiftSelectionDialog({
  open,
  onClose,
  wishlist,
  recipientName,
  selectedId,
  onSelect,
}: {
  open: boolean
  onClose: () => void
  wishlist: RecipientWishlist | null
  recipientName: string
  selectedId: string | null
  onSelect: (item: WishlistItem) => void
}) {
  const items = wishlist?.items ?? []
  return (
    <Dialog open={open} onClose={onClose} size="lg" title={`Choose from ${recipientName}’s wishlist`} description="You can still change the details afterwards.">
      {items.length === 0 ? (
        <p className="text-body-sm text-ink-muted">{wishlist ? 'Their wishlist has no items yet.' : 'They haven’t started a wishlist yet. You can add a custom gift instead.'}</p>
      ) : (
        <ul className="flex flex-col gap-2">
          {items.map((item) => {
            const price = formatPrice(item.estimatedPrice, item.currency)
            return (
              <li key={item.id} className="flex flex-wrap items-start gap-3 rounded-card border border-border p-3">
                <div className="min-w-0 flex-1">
                  <p className="text-label font-semibold text-ink">{item.productName}</p>
                  {item.description && <p className="mt-0.5 line-clamp-2 text-helper text-ink-muted">{item.description}</p>}
                  <div className="mt-1 flex flex-wrap items-center gap-2">
                    <Badge tone={priorityTones[item.priority]}>{priorityLabels[item.priority]}</Badge>
                    {price && <span className="text-helper text-ink">{price}</span>}
                    {item.productUrl && isSafeLink(item.productUrl) && (
                      <a
                        href={item.productUrl}
                        target="_blank"
                        rel="noopener noreferrer nofollow"
                        className="inline-flex items-center gap-1 text-helper text-primary underline-offset-2 hover:underline"
                      >
                        View product <ExternalLink className="size-3" aria-hidden="true" />
                        <span className="sr-only">(opens in a new tab)</span>
                      </a>
                    )}
                  </div>
                </div>
                <Button
                  size="sm"
                  variant={item.id === selectedId ? 'secondary' : 'outline'}
                  onClick={() => {
                    onSelect(item)
                    onClose()
                  }}
                >
                  {item.id === selectedId ? 'Chosen' : 'Choose'}
                </Button>
              </li>
            )
          })}
        </ul>
      )}
    </Dialog>
  )
}
