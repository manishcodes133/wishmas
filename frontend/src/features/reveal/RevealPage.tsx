import { useQueryClient } from '@tanstack/react-query'
import { Hourglass, Sparkles } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonCard } from '@/components/feedback/Skeleton'
import { Card } from '@/components/ui/Card'
import { useCurrentEvent } from '@/features/events/useCurrentEvent'
import { CompletionSummary } from './CompletionSummary'
import { Countdown } from './Countdown'
import { GiverProfile } from './GiverProfile'
import { GuessPanel } from './GuessPanel'
import { useReveal } from './hooks'
import { markRevealSeen, revealSeen } from './labels'
import { RevealAnimation } from './RevealAnimation'
import { RevealSettingsPanel } from './RevealSettingsPanel'
import type { RevealView } from './types'

/**
 * Guess Your Santa, the countdown / waiting page, the reveal itself and the completion page.
 * Everything comes from the server: the page never decides on its own that the reveal happened.
 */
export function RevealPage() {
  const event = useCurrentEvent()
  const reveal = useReveal(event.id)
  const client = useQueryClient()
  const [played, setPlayed] = useState(() => revealSeen(event.id))
  const phase = reveal.data?.phase

  // A scheduled reveal happens on the server: refresh the event's stage, chat and gifts when it lands.
  useEffect(() => {
    if (phase === 'REVEALED' && event.status !== 'COMPLETED') {
      void client.invalidateQueries({ queryKey: ['events'] })
      void client.invalidateQueries({ queryKey: ['chat'] })
      void client.invalidateQueries({ queryKey: ['gifts'] })
    }
  }, [phase, event.status, client])

  const finishAnimation = useCallback(() => {
    markRevealSeen(event.id)
    setPlayed(true)
  }, [event.id])

  if (reveal.isPending) {
    return (
      <div aria-busy="true" className="flex flex-col gap-4">
        <SkeletonCard />
        <SkeletonCard />
      </div>
    )
  }
  if (reveal.isError) {
    return <ErrorState title="We couldn’t load the reveal" error={reveal.error} onRetry={() => void reveal.refetch()} />
  }

  const data = reveal.data
  const organizerPanel = data.organizer && (
    <RevealSettingsPanel eventId={event.id} organizer={data.organizer} timeZone={data.timeZone} revealed={data.phase === 'REVEALED'} />
  )

  if (data.phase === 'REVEALED' && data.revealed) {
    if (!played && data.hasSanta) {
      return (
        <Card>
          <RevealAnimation onDone={finishAnimation} />
        </Card>
      )
    }
    const chatAvailable = event.participation.allowAnonymousChat && data.participant
    return (
      <div className="flex flex-col gap-5">
        <GiverProfile eventId={event.id} revealed={data.revealed} postReveal={data.postReveal} hasSanta={data.hasSanta} chatAvailable={chatAvailable} />
        {data.guessing.myGuesses.length > 0 && <GuessPanel eventId={event.id} guessing={data.guessing} timeZone={data.timeZone} revealed />}
        {data.summary && (
          <CompletionSummary
            eventId={event.id}
            summary={data.summary}
            postReveal={data.postReveal}
            revealedAt={data.revealed.revealedAt}
            timeZone={data.timeZone}
            wallEnabled={event.participation.wallEnabled}
          />
        )}
        {organizerPanel}
      </div>
    )
  }

  if (data.phase === 'NOT_READY') {
    return (
      <div className="flex flex-col gap-5">
        <EmptyState
          icon={<Sparkles aria-hidden="true" />}
          title={event.status === 'CANCELLED' ? 'This event was cancelled' : 'The reveal comes after the draw'}
          description={
            event.status === 'CANCELLED'
              ? 'There will be no reveal for this event.'
              : 'Once names are drawn you can guess who your Secret Santa is, and find out at the reveal.'
          }
        />
        {organizerPanel}
      </div>
    )
  }

  return (
    <div className="flex flex-col gap-5">
      <WaitingHero data={data} />
      {data.hasSanta && data.guessing.enabled && <GuessPanel eventId={event.id} guessing={data.guessing} timeZone={data.timeZone} revealed={false} />}
      {!data.hasSanta && data.participant && (
        <Alert tone="info">You joined after the draw, so there’s no Secret Santa to reveal for you this time.</Alert>
      )}
      {organizerPanel}
    </div>
  )
}

function WaitingHero({ data }: { data: RevealView }) {
  const scheduled = data.autoReveal && data.revealAt
  return (
    <Card className="relative overflow-hidden text-center">
      <span aria-hidden="true" className="pointer-events-none absolute left-6 top-4 animate-twinkle text-gold">
        ✦
      </span>
      <span aria-hidden="true" className="pointer-events-none absolute right-8 top-10 animate-twinkle text-gold [animation-delay:1.2s]">
        ✦
      </span>
      <div className="flex flex-col items-center gap-4 py-4">
        {data.phase === 'WAITING' ? (
          <Hourglass aria-hidden="true" className="size-8 text-primary" />
        ) : (
          <Sparkles aria-hidden="true" className="size-8 text-primary" />
        )}
        <h2 className="font-display text-heading text-ink">
          {data.phase === 'WAITING' ? 'Guessing has closed — the reveal is coming' : 'Who is your Secret Santa?'}
        </h2>
        {scheduled ? (
          <Countdown target={data.revealAt!} timeZone={data.timeZone} label="The big reveal in" />
        ) : (
          <p className="max-w-prose text-body text-ink-muted">
            The organizers will reveal every Secret Santa soon. You’ll get a notification when it happens.
          </p>
        )}
      </div>
    </Card>
  )
}
