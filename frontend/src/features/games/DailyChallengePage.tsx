import { CheckCircle2, Circle, Flame } from 'lucide-react'
import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { Skeleton } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { TextareaField } from '@/components/forms/TextareaField'
import { Button } from '@/components/ui/Button'
import { Card, CardHeader } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { useCurrentEvent } from '@/features/events/useCurrentEvent'
import { GameError, GameShell } from './GameShell'
import { useActivities, useCompleteDaily, useDaily } from './hooks'
import { LeaderboardCard } from './LeaderboardCard'

const dayFormat = new Intl.DateTimeFormat(undefined, { weekday: 'short', day: 'numeric', month: 'short', timeZone: 'UTC' })
const formatDay = (iso: string) => dayFormat.format(new Date(`${iso}T00:00:00Z`))

/** Daily Christmas Challenge: today's task (event time zone), a private note, streak and recent days. */
export function DailyChallengePage() {
  const event = useCurrentEvent()
  const daily = useDaily(event.id)
  const complete = useCompleteDaily(event.id)
  const toast = useToast()
  const [response, setResponse] = useState('')
  const participant = useActivities(event.id).data?.participant ?? false

  return (
    <GameShell eventId={event.id} title="Daily challenge" intro="A new festive challenge every day. Your note is private.">
      {daily.isPending ? (
        <Skeleton className="h-56 w-full" />
      ) : daily.isError ? (
        <GameError error={daily.error} onRetry={() => void daily.refetch()} what="The daily challenge" />
      ) : (
        <>
          <Card className="flex flex-col gap-3">
            <p className="text-caption text-ink-subtle">{formatDay(daily.data.date)}</p>
            <h3 className="text-heading text-ink">{daily.data.challenge.title}</h3>
            <p className="text-body text-ink">{daily.data.challenge.description}</p>
            {daily.data.completedToday ? (
              <div className="flex flex-col gap-2">
                <p className="inline-flex items-center gap-1.5 text-label font-semibold text-success">
                  <CheckCircle2 className="size-4" aria-hidden="true" />
                  Done for today. See you tomorrow!
                </p>
                {daily.data.myResponse && (
                  <blockquote className="rounded-card bg-surface-muted p-3 text-body-sm whitespace-pre-wrap text-ink">{daily.data.myResponse}</blockquote>
                )}
              </div>
            ) : !participant ? null : (
              <form
                className="flex flex-col gap-2"
                onSubmit={(e) => {
                  e.preventDefault()
                  complete.mutate(response, {
                    onSuccess: () => {
                      setResponse('')
                      toast.success('Challenge complete!')
                    },
                  })
                }}
              >
                {complete.isError && (
                  <Alert tone="warning" title="That didn’t work">
                    {describeAuthError(complete.error)}
                  </Alert>
                )}
                <TextareaField
                  label="How did it go?"
                  optional
                  rows={3}
                  maxLength={500}
                  showCount
                  value={response}
                  onChange={(e) => setResponse(e.target.value)}
                />
                <Button type="submit" className="self-start" isLoading={complete.isPending}>
                  Mark as done
                </Button>
              </form>
            )}
            {daily.data.completedTodayCount != null && (
              <p className="text-helper text-ink-muted">
                {daily.data.completedTodayCount} {daily.data.completedTodayCount === 1 ? 'participant has' : 'participants have'} completed today’s challenge.
              </p>
            )}
          </Card>

          <Card>
            <CardHeader
              icon={<Flame aria-hidden="true" />}
              title={`${daily.data.streak}-day streak`}
              description={`${daily.data.completions} ${daily.data.completions === 1 ? 'challenge' : 'challenges'} completed`}
            />
            <ul className="mt-4 flex flex-col gap-2">
              {daily.data.recent.map((d) => (
                <li key={d.date} className="flex items-center gap-3 text-body-sm">
                  {d.completed ? (
                    <CheckCircle2 className="size-4 text-success" aria-label="Completed" />
                  ) : (
                    <Circle className="size-4 text-ink-subtle" aria-label="Not completed" />
                  )}
                  <span className="w-28 text-ink-muted">{formatDay(d.date)}</span>
                  <span className="text-ink">{d.title}</span>
                </li>
              ))}
            </ul>
          </Card>
          <LeaderboardCard eventId={event.id} activity="DAILY_CHALLENGE" title="Challenge leaderboard" />
        </>
      )}
    </GameShell>
  )
}
