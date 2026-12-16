import { Gift, MessageCircle, PartyPopper } from 'lucide-react'
import { Alert } from '@/components/feedback/Alert'
import { Badge } from '@/components/ui/Badge'
import { ButtonLink } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { PersonAvatar } from './PersonAvatar'
import type { PostReveal, Revealed } from './types'

/** The caller's own Secret Santa, after the reveal. Nobody else's pair is ever shown. */
export function GiverProfile({
  eventId,
  revealed,
  postReveal,
  hasSanta,
  chatAvailable,
}: {
  eventId: string
  revealed: Revealed
  postReveal?: PostReveal
  hasSanta: boolean
  chatAvailable: boolean
}) {
  const giver = revealed.giver
  if (!hasSanta || !giver) {
    return (
      <Card className="animate-reveal-rise text-center">
        <PartyPopper aria-hidden="true" className="mx-auto size-10 text-gold" />
        <h2 className="mt-3 font-display text-heading text-ink">The Secret Santas are revealed!</h2>
        <p className="mt-2 text-body text-ink-muted">You weren’t part of this draw, so there’s no Santa to reveal for you.</p>
      </Card>
    )
  }
  return (
    <Card className="animate-reveal-rise overflow-hidden p-0">
      <div className="bg-primary px-6 py-6 text-center text-white">
        <p className="text-label uppercase tracking-wider text-gold-300">Your Secret Santa was…</p>
      </div>
      <div className="flex flex-col items-center gap-3 px-6 pb-6 text-center">
        <div className="-mt-8 rounded-full border-4 border-surface bg-surface shadow-raised">
          <PersonAvatar userId={giver.userId} name={giver.name} hasAvatar={giver.hasAvatar} size="xl" />
        </div>
        <h2 className="font-display text-heading text-ink">{giver.name}</h2>
        {giver.username && <p className="text-body-sm text-ink-muted">@{giver.username}</p>}
        {giver.bio && <p className="max-w-prose text-body text-ink-muted">{giver.bio}</p>}
        {revealed.guessedRight !== undefined && (
          <Badge tone={revealed.guessedRight ? 'success' : 'neutral'}>
            {revealed.guessedRight ? 'You guessed right! 🎉' : 'Your guess was off this time'}
          </Badge>
        )}
        <div className="mt-2 flex flex-wrap justify-center gap-2">
          <ButtonLink to={`/app/events/${eventId}/gift`} variant="secondary" leftIcon={<Gift aria-hidden="true" />}>
            See your gift
          </ButtonLink>
          {chatAvailable && (
            <ButtonLink to={`/app/events/${eventId}/chat`} variant="outline" leftIcon={<MessageCircle aria-hidden="true" />}>
              {postReveal?.chat === 'READ_ONLY' || postReveal?.archived ? 'Read your chat' : 'Say thank you'}
            </ButtonLink>
          )}
        </div>
      </div>
      {revealed.message && (
        <div className="border-t border-border px-6 py-4">
          <Alert tone="info" title="A message from the organizers">
            <span className="whitespace-pre-line">{revealed.message}</span>
          </Alert>
        </div>
      )}
    </Card>
  )
}
