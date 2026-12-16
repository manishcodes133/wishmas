import { Check, HelpCircle, Search, X } from 'lucide-react'
import { useMemo, useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { useToast } from '@/components/feedback/useToast'
import { ConfirmDialog } from '@/components/overlay/ConfirmDialog'
import { TextField } from '@/components/forms/TextField'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { Card, CardHeader } from '@/components/ui/Card'
import { cn } from '@/lib/cn'
import { describeAuthError } from '@/features/auth/errors'
import { formatInZone } from '@/features/events/labels'
import { useSubmitGuess } from './hooks'
import { PersonAvatar } from './PersonAvatar'
import type { Guessing } from './types'

/**
 * "Guess your Santa". The server answers every guess the same way, right or wrong; whether a guess
 * was right is only shown after the reveal.
 */
export function GuessPanel({ eventId, guessing, timeZone, revealed }: { eventId: string; guessing: Guessing; timeZone: string; revealed: boolean }) {
  const toast = useToast()
  const submit = useSubmitGuess(eventId)
  const [query, setQuery] = useState('')
  const [selected, setSelected] = useState<string | null>(null)
  const [confirming, setConfirming] = useState(false)
  const left = guessing.maxGuesses - guessing.used
  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase()
    return q ? guessing.candidates.filter((c) => c.name.toLowerCase().includes(q)) : guessing.candidates
  }, [guessing.candidates, query])
  const chosen = guessing.candidates.find((c) => c.userId === selected)

  const send = () => {
    if (!selected) return
    submit.mutate(selected, {
      onSuccess: () => {
        toast.success('Guess saved', 'We’ll tell you if you were right at the reveal.')
        setSelected(null)
        setConfirming(false)
      },
      onError: (e) => {
        toast.error('Couldn’t save your guess', describeAuthError(e))
        setConfirming(false)
      },
    })
  }

  return (
    <Card>
      <CardHeader
        icon={<HelpCircle aria-hidden="true" />}
        title="Guess your Secret Santa"
        description={
          guessing.maxGuesses === 1
            ? 'You have one guess. Choose carefully!'
            : `You have ${guessing.maxGuesses} guesses. You can’t change a guess once it’s made.`
        }
        action={<Badge tone={left > 0 && guessing.open ? 'gold' : 'neutral'}>{guessing.used} of {guessing.maxGuesses} used</Badge>}
      />

      {guessing.myGuesses.length > 0 && (
        <ul className="mt-4 flex flex-col gap-2" aria-label="Your guesses">
          {guessing.myGuesses.map((g) => (
            <li key={g.guessedUserId} className="flex items-center gap-3 rounded-control border border-border px-3 py-2">
              <PersonAvatar userId={g.guessedUserId} name={g.name} hasAvatar={g.hasAvatar} size="sm" />
              <span className="flex-1 text-body">{g.name}</span>
              {revealed && g.correct !== undefined ? (
                g.correct ? (
                  <Badge tone="success">
                    <Check aria-hidden="true" className="size-3.5" /> Right!
                  </Badge>
                ) : (
                  <Badge tone="neutral">
                    <X aria-hidden="true" className="size-3.5" /> Not this time
                  </Badge>
                )
              ) : (
                <span className="text-caption text-ink-muted">Guess {g.attemptNo}</span>
              )}
            </li>
          ))}
        </ul>
      )}

      {!guessing.open ? (
        guessing.closedReason && (
          <Alert tone="info" className="mt-4">
            {guessing.closedReason}
          </Alert>
        )
      ) : left <= 0 ? (
        <Alert tone="info" className="mt-4">
          You’ve used all your guesses. Wait for the reveal to find out!
        </Alert>
      ) : (
        <div className="mt-4 flex flex-col gap-3">
          {guessing.closesAt && <p className="text-body-sm text-ink-muted">Guessing closes {formatInZone(guessing.closesAt, timeZone)}.</p>}
          {guessing.candidates.length > 8 && (
            <TextField
              label="Search participants"
              hideLabel
              placeholder="Search participants"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              leading={<Search aria-hidden="true" />}
            />
          )}
          <fieldset>
            <legend className="sr-only">Who do you think your Secret Santa is?</legend>
            {filtered.length === 0 ? (
              <p className="text-body-sm text-ink-muted">Nobody matches “{query}”.</p>
            ) : (
              <div className="grid max-h-80 gap-2 overflow-y-auto pr-1 sm:grid-cols-2">
                {filtered.map((c) => (
                  <label
                    key={c.userId}
                    className={cn(
                      'flex cursor-pointer items-center gap-3 rounded-control border px-3 py-2 transition-colors focus-within:outline-2 focus-within:outline-focus',
                      selected === c.userId ? 'border-primary bg-primary-soft' : 'border-border hover:bg-surface-muted',
                    )}
                  >
                    <input
                      type="radio"
                      name="santa-guess"
                      value={c.userId}
                      checked={selected === c.userId}
                      onChange={() => setSelected(c.userId)}
                      className="sr-only"
                    />
                    <PersonAvatar userId={c.userId} name={c.name} hasAvatar={c.hasAvatar} size="sm" />
                    <span className="text-body">{c.name}</span>
                  </label>
                ))}
              </div>
            )}
          </fieldset>
          <div>
            <Button disabled={!selected} onClick={() => setConfirming(true)}>
              Submit guess
            </Button>
          </div>
        </div>
      )}

      <ConfirmDialog
        open={confirming}
        onClose={() => setConfirming(false)}
        onConfirm={send}
        title={chosen ? `Guess ${chosen.name}?` : 'Submit guess?'}
        description="Guesses can’t be changed or withdrawn. You’ll find out if you were right at the reveal."
        confirmLabel="Submit guess"
        isPending={submit.isPending}
      />
    </Card>
  )
}
