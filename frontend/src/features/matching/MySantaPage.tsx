import { EyeOff, Gift } from 'lucide-react'
import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { Skeleton } from '@/components/feedback/Skeleton'
import { Button } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { useCurrentEvent } from '@/features/events/useCurrentEvent'
import { RecipientWishlistView } from '@/features/wishlists/RecipientWishlistView'
import { useMyAssignment } from './hooks'

/**
 * The caller's own recipient. Hidden until they choose to reveal it (people look at this with others
 * around) and fetched only then; the response is not cached by the browser or kept by the app.
 */
export function MySantaPage() {
  const event = useCurrentEvent()
  const [revealed, setRevealed] = useState(false)
  const { data, isPending, isError, error, refetch } = useMyAssignment(event.id, revealed)

  if (!revealed) {
    return (
      <Card className="flex flex-col items-center gap-4 py-10 text-center">
        <Gift className="size-10 text-primary" aria-hidden="true" />
        <div>
          <h2 className="text-heading text-ink">Your Secret Santa assignment</h2>
          <p className="mt-1 text-body-sm text-ink-muted">Make sure nobody is looking over your shoulder.</p>
        </div>
        <Button onClick={() => setRevealed(true)}>Reveal whom I’m giving to</Button>
      </Card>
    )
  }
  if (isPending) {
    return <Skeleton className="h-64 w-full" />
  }
  if (isError) {
    return <ErrorState title="We couldn’t load your assignment" error={error} onRetry={() => void refetch()} />
  }
  if (!data.participating) {
    return <EmptyState title="You’re not taking part" description="Only confirmed participants get a Secret Santa assignment." />
  }
  if (!data.matched) {
    return <EmptyState title="Not matched yet" description="The organizers haven’t run the draw yet. Your recipient will appear here once they have." />
  }
  if (!data.recipientName) {
    return <EmptyState title="No assignment for you" description="You joined after the draw, so you weren’t included in it. Ask an organizer if this is unexpected." />
  }

  return (
    <div className="flex flex-col gap-5">
      {data.reassigned && (
        <Alert tone="warning" title="Your assignment changed">
          The organizers redid the matching, so this may be a different person from before.
        </Alert>
      )}
      <div className="flex justify-end">
        <Button variant="ghost" size="sm" leftIcon={<EyeOff aria-hidden="true" />} onClick={() => setRevealed(false)}>
          Hide
        </Button>
      </div>
      <RecipientWishlistView recipientName={data.recipientName} wishlist={data.recipientWishlist} />
    </div>
  )
}
