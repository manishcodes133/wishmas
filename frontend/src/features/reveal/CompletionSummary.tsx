import { Archive, Gift, HelpCircle, PartyPopper, Users } from 'lucide-react'
import { Alert } from '@/components/feedback/Alert'
import { StatCard } from '@/components/ui/StatCard'
import { Card, CardHeader } from '@/components/ui/Card'
import { ButtonLink } from '@/components/ui/Button'
import { formatInZone } from '@/features/events/labels'
import type { PostReveal, RevealSummary } from './types'

const chatLine: Record<PostReveal['chat'], string> = {
  READ_ONLY: 'Chats stay readable, but no new messages can be sent.',
  ANONYMOUS: 'Chats stay open and Santas keep their festive names.',
  IDENTIFIED: 'Chats stay open, now with real names.',
}

/** Event completion: aggregate figures only (no names, no pairs) and what stays open afterwards. */
export function CompletionSummary({
  eventId,
  summary,
  postReveal,
  revealedAt,
  timeZone,
  wallEnabled,
}: {
  eventId: string
  summary: RevealSummary
  postReveal?: PostReveal
  revealedAt: string
  timeZone: string
  wallEnabled: boolean
}) {
  return (
    <Card>
      <CardHeader
        icon={<PartyPopper aria-hidden="true" />}
        title="Event complete"
        description={`Revealed ${formatInZone(revealedAt, timeZone)}. Thank you for taking part!`}
      />
      <div className="mt-4 grid gap-3 sm:grid-cols-3">
        <StatCard label="Participants" value={summary.participants} icon={<Users aria-hidden="true" />} />
        <StatCard label="Gifts delivered" value={summary.giftsDelivered} icon={<Gift aria-hidden="true" />} />
        <StatCard
          label="Guessed their Santa"
          value={summary.correctGuessers != null ? `${summary.correctGuessers} of ${summary.guessers}` : summary.guessers}
          description={summary.guessers === 0 ? 'Nobody made a guess' : 'of those who guessed'}
          icon={<HelpCircle aria-hidden="true" />}
        />
      </div>
      {postReveal && (
        <div className="mt-4 flex flex-col gap-2">
          {postReveal.archived ? (
            <Alert tone="info" title="Archived">
              This event was archived {formatInZone(postReveal.archivedAt, timeZone)}. Everything is kept but read-only.
            </Alert>
          ) : (
            <ul className="flex flex-col gap-1 text-body-sm text-ink-muted">
              <li>{chatLine[postReveal.chat]}</li>
              <li>{postReveal.giftUpdates ? 'Gift tracking stays open, so you can still confirm gifts.' : 'Gift tracking is closed.'}</li>
              {postReveal.archivesAt && (
                <li className="flex items-center gap-1">
                  <Archive aria-hidden="true" className="size-4" /> Archives {formatInZone(postReveal.archivesAt, timeZone)}.
                </li>
              )}
            </ul>
          )}
        </div>
      )}
      <div className="mt-4 flex flex-wrap gap-2">
        {wallEnabled && (
          <ButtonLink to={`/app/events/${eventId}/wall`} variant="outline" size="sm">
            Christmas Wall
          </ButtonLink>
        )}
        <ButtonLink to={`/app/events/${eventId}`} variant="ghost" size="sm">
          Event overview
        </ButtonLink>
      </div>
    </Card>
  )
}
