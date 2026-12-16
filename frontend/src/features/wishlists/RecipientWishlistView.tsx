import { CheckCircle2 } from 'lucide-react'
import { EmptyState } from '@/components/feedback/EmptyState'
import { Card } from '@/components/ui/Card'
import type { RecipientWishlist } from './types'
import { WishlistItemCard } from './WishlistItemCard'

/** Read-only wishlist, as the assigned Secret Santa sees it. */
export function RecipientWishlistView({ wishlist, recipientName }: { wishlist: RecipientWishlist | null; recipientName: string }) {
  if (!wishlist) {
    return <EmptyState title={`${recipientName} hasn’t written a wishlist yet`} description="Check back later — you’ll see it here as soon as they add one." />
  }
  const details: [string, string | null][] = [
    ['About me', wishlist.introduction],
    ['I like', wishlist.preferences],
    ['Sizes', wishlist.clothingSize],
    ['Good to know', wishlist.giftNotes],
  ]
  return (
    <div className="flex flex-col gap-4">
      <Card>
        <div className="flex flex-wrap items-center gap-2">
          <h3 className="text-subheading text-ink">{wishlist.title}</h3>
          {wishlist.completed && (
            <span className="inline-flex items-center gap-1 text-body-sm text-success">
              <CheckCircle2 className="size-4" aria-hidden="true" /> Complete
            </span>
          )}
        </div>
        <dl className="mt-3 grid gap-x-4 gap-y-2 sm:grid-cols-[8rem_1fr]">
          {details
            .filter(([, value]) => value)
            .map(([label, value]) => (
              <div key={label} className="contents">
                <dt className="text-body-sm text-ink-muted">{label}</dt>
                <dd className="whitespace-pre-line break-words text-body-sm text-ink">{value}</dd>
              </div>
            ))}
        </dl>
        <p className="mt-3 text-helper text-ink-muted">Last updated {new Date(wishlist.updatedAt).toLocaleString()}</p>
      </Card>
      {wishlist.items.length === 0 ? (
        <p className="text-body-sm text-ink-muted">No items yet.</p>
      ) : (
        <ul className="flex flex-col gap-3">
          {wishlist.items.map((item) => (
            <li key={item.id}>
              <WishlistItemCard item={item} />
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
