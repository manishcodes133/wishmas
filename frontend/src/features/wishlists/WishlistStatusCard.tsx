import { ListChecks } from 'lucide-react'
import { useState } from 'react'
import { ProgressBar } from '@/components/feedback/Progress'
import { Dialog } from '@/components/overlay/Dialog'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { Card, CardHeader } from '@/components/ui/Card'
import { useSharedWishlist, useWishlistStatus } from './hooks'
import { RecipientWishlistView } from './RecipientWishlistView'

/**
 * Organizers see whether each confirmed participant's wishlist is ready, never what is on it, unless
 * its owner chose to share it with organizers.
 */
export function WishlistStatusCard({ eventId }: { eventId: string }) {
  const { data } = useWishlistStatus(eventId, true)
  const [viewing, setViewing] = useState<{ id: string; name: string } | null>(null)
  const shared = useSharedWishlist(eventId, viewing?.id ?? null)
  if (!data || data.participants === 0) return null

  return (
    <Card>
      <CardHeader icon={<ListChecks aria-hidden="true" />} title="Wishlists" description="Completion only — contents stay private unless a participant shares them with organizers." />
      <ProgressBar value={data.completed} max={data.participants} label={`${data.completed} of ${data.participants} complete · ${data.withWishlist} started`} size="sm" />
      <ul className="mt-4 flex flex-col divide-y divide-border">
        {data.entries.map((e) => (
          <li key={e.participantId} className="flex flex-wrap items-center gap-2 py-2">
            <span className="min-w-0 flex-1 truncate text-body-sm text-ink">{e.name}</span>
            {e.completed ? <Badge tone="success">Complete</Badge> : e.hasWishlist ? <Badge tone="gold">{e.itemCount} items · in progress</Badge> : <Badge>Not started</Badge>}
            {e.sharedWishlistId && (
              <Button size="sm" variant="ghost" onClick={() => setViewing({ id: e.sharedWishlistId!, name: e.name })}>
                View
              </Button>
            )}
          </li>
        ))}
      </ul>
      <Dialog open={!!viewing} onClose={() => setViewing(null)} size="lg" title={`${viewing?.name ?? ''}’s wishlist`} description="Shared with organizers by its owner.">
        {shared.data && <RecipientWishlistView recipientName={viewing?.name ?? ''} wishlist={{ ...shared.data }} />}
      </Dialog>
    </Card>
  )
}
