import { useQueryClient } from '@tanstack/react-query'
import { CheckCircle2, PartyPopper, XCircle } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { Skeleton } from '@/components/feedback/Skeleton'
import { ProgressBar } from '@/components/feedback/Progress'
import { Button } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { cn } from '@/lib/cn'
import { describeAuthError } from '@/features/auth/errors'
import { useCurrentEvent } from '@/features/events/useCurrentEvent'
import { GameError, GameShell } from './GameShell'
import { gameKeys, useAnswerTrivia, useStartTrivia, useTriviaSession } from './hooks'
import { LeaderboardCard } from './LeaderboardCard'
import type { AnswerResult, TriviaSession } from './types'

/** Christmas Trivia: one question at a time; the server checks answers and keeps the score. */
export function TriviaPage() {
  const event = useCurrentEvent()
  const client = useQueryClient()
  const session = useTriviaSession(event.id)
  const start = useStartTrivia(event.id)
  const answer = useAnswerTrivia(event.id)
  const [feedback, setFeedback] = useState<{ chosen: number; result: AnswerResult } | null>(null)
  const [last, setLast] = useState<TriviaSession | null>(null)

  const next = () => {
    if (!feedback) return
    if (feedback.result.session.finished) {
      setLast(feedback.result.session)
      client.setQueryData(gameKeys.trivia(event.id), null)
    } else {
      client.setQueryData(gameKeys.trivia(event.id), feedback.result.session)
    }
    setFeedback(null)
  }

  const shell = (children: ReactNode) => (
    <GameShell eventId={event.id} title="Christmas Trivia" intro="10 points for every correct answer. Your best attempt counts.">
      {children}
    </GameShell>
  )

  if (session.isPending) return shell(<Skeleton className="h-64 w-full" />)
  if (session.isError) return shell(<GameError error={session.error} onRetry={() => void session.refetch()} what="Trivia" />)

  const current = session.data
  if (!current || (!current.current && !feedback)) {
    return shell(
      <>
        {last && (
          <Card className="flex flex-col items-center gap-2 py-8 text-center">
            <PartyPopper className="size-10 text-gold-ink" aria-hidden="true" />
            <p className="text-heading text-ink">{last.score} points</p>
            <p className="text-body-sm text-ink-muted">
              {last.correctCount} of {last.total} correct · attempt {last.attemptNo} of {last.maxAttempts}
            </p>
          </Card>
        )}
        {start.isError && (
          <Alert tone="warning" title="You can’t start an attempt">
            {describeAuthError(start.error)}
          </Alert>
        )}
        <Button className="self-start" isLoading={start.isPending} onClick={() => start.mutate()}>
          {last ? 'Play again' : 'Start the quiz'}
        </Button>
        <LeaderboardCard eventId={event.id} activity="TRIVIA" title="Trivia leaderboard" />
      </>,
    )
  }

  const shown = feedback ? null : current.current
  const question = feedback ? current.current : shown
  if (!question) return shell(<Skeleton className="h-64 w-full" />)

  return shell(
    <Card className="flex flex-col gap-4">
      <div className="flex items-center justify-between text-label text-ink-muted">
        <span>
          Question {question.position + 1} of {current.total}
        </span>
        <span>{feedback ? feedback.result.session.score : current.score} points</span>
      </div>
      <ProgressBar value={((feedback ? feedback.result.session.answered : current.answered) / current.total) * 100} label="Quiz progress" />
      <h3 className="text-subheading text-ink">{question.question}</h3>
      <div className="grid gap-2 sm:grid-cols-2" role="group" aria-label="Answers">
        {question.options.map((option, i) => {
          const isCorrect = feedback && i === feedback.result.correctIndex
          const isWrongPick = feedback && i === feedback.chosen && !feedback.result.correct
          return (
            <button
              key={i}
              type="button"
              disabled={!!feedback || answer.isPending}
              onClick={() =>
                answer.mutate(
                  { sessionId: current.id, position: question.position, choice: i },
                  { onSuccess: (result) => setFeedback({ chosen: i, result }) },
                )
              }
              className={cn(
                'flex min-h-12 items-center justify-between gap-2 rounded-control border px-4 py-2 text-left text-body-sm transition-colors',
                'focus-visible:outline-2 focus-visible:outline-focus disabled:cursor-default',
                isCorrect ? 'border-success bg-success-soft text-ink' : isWrongPick ? 'border-danger bg-danger-soft text-ink' : 'border-border hover:bg-surface-muted',
              )}
            >
              {option}
              {isCorrect && <CheckCircle2 className="size-5 shrink-0 text-success" aria-label="Correct answer" />}
              {isWrongPick && <XCircle className="size-5 shrink-0 text-danger" aria-label="Your answer" />}
            </button>
          )
        })}
      </div>
      {answer.isError && (
        <Alert tone="danger" title="Your answer wasn’t saved">
          {describeAuthError(answer.error)}
        </Alert>
      )}
      {feedback && (
        <div className="flex flex-wrap items-center justify-between gap-3" role="status">
          <p className={cn('text-label font-semibold', feedback.result.correct ? 'text-success' : 'text-danger')}>
            {feedback.result.correct ? `Correct! +${feedback.result.points}` : 'Not quite.'}
          </p>
          <Button onClick={next}>{feedback.result.session.finished ? 'See your score' : 'Next question'}</Button>
        </div>
      )}
    </Card>,
  )
}
