import { CheckCircle2, Flag } from 'lucide-react'
import { useState } from 'react'
import { Skeleton } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { TextField } from '@/components/forms/TextField'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { useCurrentEvent } from '@/features/events/useCurrentEvent'
import { GameError, GameShell } from './GameShell'
import { useEmojiBoard, useGiveUpEmoji, useGuessEmoji } from './hooks'
import { LeaderboardCard } from './LeaderboardCard'
import type { Puzzle } from './types'

/** Emoji guessing: three guesses per puzzle, 3/2/1 points. Answers come from the server once a puzzle is over. */
export function EmojiPage() {
  const event = useCurrentEvent()
  const board = useEmojiBoard(event.id)

  return (
    <GameShell
      eventId={event.id}
      title="Emoji guessing"
      intro="Guess the festive song, film or tradition. Three guesses each: 3 points first time, then 2, then 1. Small typos are fine."
    >
      {board.isPending ? (
        <Skeleton className="h-64 w-full" />
      ) : board.isError ? (
        <GameError error={board.error} onRetry={() => void board.refetch()} what="Emoji guessing" />
      ) : (
        <>
          <p className="text-label text-ink-muted" role="status">
            {board.data.solved} of {board.data.puzzles.length} solved · {board.data.points} points
          </p>
          <ul className="grid gap-4 sm:grid-cols-2">
            {board.data.puzzles.map((p) => (
              <li key={p.key}>
                <PuzzleCard eventId={event.id} puzzle={p} />
              </li>
            ))}
          </ul>
          <LeaderboardCard eventId={event.id} activity="EMOJI" title="Emoji leaderboard" />
        </>
      )}
    </GameShell>
  )
}

function PuzzleCard({ eventId, puzzle }: { eventId: string; puzzle: Puzzle }) {
  const toast = useToast()
  const guess = useGuessEmoji(eventId)
  const giveUp = useGiveUpEmoji(eventId)
  const [value, setValue] = useState('')
  const [wrong, setWrong] = useState(false)
  const left = puzzle.maxGuesses - puzzle.attempts

  return (
    <Card className="flex h-full flex-col gap-3">
      <div className="flex items-start justify-between gap-2">
        <p className="text-4xl leading-tight" role="img" aria-label={`Emoji puzzle, hint: ${puzzle.hint}`}>
          {puzzle.emoji}
        </p>
        <Badge tone="neutral">{puzzle.hint}</Badge>
      </div>
      {puzzle.finished ? (
        <div className="mt-auto">
          {puzzle.solved ? (
            <p className="inline-flex items-center gap-1.5 text-label font-semibold text-success">
              <CheckCircle2 className="size-4" aria-hidden="true" />
              {puzzle.answer} · +{puzzle.points}
            </p>
          ) : (
            <p className="text-body-sm text-ink-muted">
              It was <span className="font-semibold text-ink">{puzzle.answer}</span>
            </p>
          )}
        </div>
      ) : (
        <form
          className="mt-auto flex flex-col gap-2"
          onSubmit={(e) => {
            e.preventDefault()
            if (!value.trim()) return
            guess.mutate(
              { key: puzzle.key, guess: value.trim() },
              {
                onSuccess: (r) => {
                  setWrong(!r.correct)
                  if (r.correct) toast.success(`Correct! +${r.puzzle.points}`)
                  else setValue('')
                },
                onError: (err) => toast.error('Your guess wasn’t checked', describeAuthError(err)),
              },
            )
          }}
        >
          <TextField
            label="Your guess"
            hideLabel
            placeholder="Your guess"
            maxLength={100}
            value={value}
            error={wrong ? `Not quite. ${left} ${left === 1 ? 'guess' : 'guesses'} left.` : undefined}
            onChange={(e) => setValue(e.target.value)}
          />
          <div className="flex items-center justify-between gap-2">
            <button
              type="button"
              className="inline-flex items-center gap-1 text-caption text-ink-muted hover:text-ink"
              disabled={giveUp.isPending}
              onClick={() => giveUp.mutate(puzzle.key)}
            >
              <Flag className="size-3.5" aria-hidden="true" />
              Show the answer
            </button>
            <Button type="submit" size="sm" disabled={!value.trim()} isLoading={guess.isPending}>
              Guess
            </Button>
          </div>
        </form>
      )}
    </Card>
  )
}
