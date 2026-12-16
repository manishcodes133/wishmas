import { ArrowRight, Gamepad2 } from 'lucide-react'
import { Link } from 'react-router'
import { Alert } from '@/components/feedback/Alert'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { Card } from '@/components/ui/Card'
import { useCurrentEvent } from '@/features/events/useCurrentEvent'
import { ActivitySettingsPanel } from './ActivitySettingsPanel'
import { useActivities } from './hooks'
import { activityInfo } from './labels'
import { LeaderboardCard } from './LeaderboardCard'
import type { ActivityView, LeaderboardActivity } from './types'

function summary(a: ActivityView): string | null {
  const p = a.progress
  if (!p) return null
  switch (a.settings.activity) {
    case 'TRIVIA':
      if (p.inProgress) return 'Attempt in progress'
      return p.bestScore != null
        ? `Best score ${p.bestScore} · ${p.attemptsUsed}/${a.settings.maxAttempts} attempts`
        : `${a.settings.maxAttempts} ${a.settings.maxAttempts === 1 ? 'attempt' : 'attempts'}`
    case 'EMOJI':
      return `${p.solved ?? 0} of ${p.total ?? 0} solved · ${p.points ?? 0} points`
    case 'DAILY_CHALLENGE':
      return p.doneToday ? `Done today · ${p.streak ?? 0}-day streak` : `Today’s challenge is waiting${p.streak ? ` · ${p.streak}-day streak` : ''}`
    case 'SPIN_WHEEL':
      return p.spunToday ? 'You’ve spun today' : 'Your spin for today is ready'
    case 'GREETING_CARDS':
      return p.unreadCards ? `${p.unreadCards} new ${p.unreadCards === 1 ? 'card' : 'cards'}` : 'Send a card to someone'
  }
}

/** Event games dashboard: enabled activities with the caller's progress, leaderboards and (organizers) setup. */
export function GamesPage() {
  const event = useCurrentEvent()
  const overview = useActivities(event.id)

  if (overview.isPending) return <SkeletonList rows={4} />
  if (overview.isError) return <ErrorState title="We couldn’t load the games" error={overview.error} onRetry={() => void overview.refetch()} />

  const data = overview.data
  const enabled = data.activities.filter((a) => a.settings.enabled)
  const boards = enabled.filter(
    (a): a is ActivityView & { settings: { activity: LeaderboardActivity } } =>
      (a.settings.activity === 'TRIVIA' || a.settings.activity === 'EMOJI' || a.settings.activity === 'DAILY_CHALLENGE') && a.settings.leaderboardEnabled,
  )

  return (
    <div className="flex flex-col gap-6">
      {data.readOnlyReason && (
        <Alert tone="info" title="Activities are paused">
          {data.readOnlyReason}
        </Alert>
      )}
      {!data.participant && enabled.length > 0 && (
        <Alert tone="info" title="Organizer view">
          Only confirmed participants can play. You can set up activities and follow the leaderboards.
        </Alert>
      )}

      {enabled.length === 0 && !data.canConfigure ? (
        <EmptyState
          icon={<Gamepad2 aria-hidden="true" />}
          title="No activities yet"
          description="The organizers haven’t switched on any games or cards for this event."
        />
      ) : (
        enabled.length > 0 && (
          <section aria-label="Activities" className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {enabled.map((a) => {
              const info = activityInfo[a.settings.activity]
              const line = summary(a)
              return (
                <Link
                  key={a.settings.activity}
                  to={`/app/events/${event.id}/${info.path}`}
                  className="group rounded-card focus-visible:outline-2 focus-visible:outline-focus"
                >
                  <Card className="flex h-full flex-col gap-2 transition-shadow group-hover:shadow-raised">
                    <span className="text-3xl" aria-hidden="true">
                      {info.emoji}
                    </span>
                    <h2 className="text-subheading text-ink">{info.title}</h2>
                    <p className="flex-1 text-body-sm text-ink-muted">{info.description}</p>
                    {line && <p className="text-label text-primary">{line}</p>}
                    <span className="inline-flex items-center gap-1 text-label text-ink group-hover:text-primary">
                      {data.participant ? 'Open' : 'View'}
                      <ArrowRight className="size-4" aria-hidden="true" />
                    </span>
                  </Card>
                </Link>
              )
            })}
          </section>
        )
      )}

      {boards.length > 0 && (
        <section aria-label="Leaderboards" className="grid gap-4 lg:grid-cols-3">
          {boards.map((a) => (
            <LeaderboardCard key={a.settings.activity} eventId={event.id} activity={a.settings.activity} title={activityInfo[a.settings.activity].title} />
          ))}
        </section>
      )}

      {data.canConfigure && <ActivitySettingsPanel eventId={event.id} overview={data} />}
    </div>
  )
}
