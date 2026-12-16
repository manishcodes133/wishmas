import { CheckCircle2, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { Skeleton } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { TextField } from '@/components/forms/TextField'
import { Dialog } from '@/components/overlay/Dialog'
import { Button } from '@/components/ui/Button'
import { buttonStyles } from '@/components/ui/buttonStyles'
import { describeAuthError } from '@/features/auth/errors'
import { useAddCustomQuestion, useCustomQuestions, useDeleteCustomQuestion } from './hooks'

const emptyOptions = ['', '', '', '']

/** Organizers: the event's own trivia questions ("Your questions" set). Answers are visible only here. */
export function CustomQuestionsDialog({ eventId, open, onClose }: { eventId: string; open: boolean; onClose: () => void }) {
  const toast = useToast()
  const questions = useCustomQuestions(eventId, open)
  const add = useAddCustomQuestion(eventId)
  const remove = useDeleteCustomQuestion(eventId)
  const [question, setQuestion] = useState('')
  const [options, setOptions] = useState(emptyOptions)
  const [correct, setCorrect] = useState(0)
  const filled = options.map((o) => o.trim()).filter(Boolean)
  const valid = question.trim().length >= 5 && filled.length >= 2 && options[correct]?.trim()

  const submit = () => {
    // Keep the chosen correct answer's position after dropping empty options.
    const kept = options.map((o, i) => ({ o: o.trim(), i })).filter((x) => x.o)
    add.mutate(
      { question: question.trim(), options: kept.map((x) => x.o), correctIndex: kept.findIndex((x) => x.i === correct) },
      {
        onSuccess: () => {
          setQuestion('')
          setOptions(emptyOptions)
          setCorrect(0)
          toast.success('Question added')
        },
      },
    )
  }

  return (
    <Dialog
      open={open}
      onClose={onClose}
      size="lg"
      title="Your trivia questions"
      description="Add them to the quiz by ticking “Your questions” in the trivia settings."
      footer={
        <Button variant="ghost" onClick={onClose}>
          Done
        </Button>
      }
    >
      <div className="flex flex-col gap-5">
        <form
          className="flex flex-col gap-3 rounded-card border border-border p-4"
          onSubmit={(e) => {
            e.preventDefault()
            if (valid) submit()
          }}
        >
          {add.isError && (
            <Alert tone="danger" title="The question wasn’t added">
              {describeAuthError(add.error)}
            </Alert>
          )}
          <TextField label="Question" maxLength={300} value={question} onChange={(e) => setQuestion(e.target.value)} />
          <fieldset className="flex flex-col gap-2">
            <legend className="mb-1 text-label text-ink">Answers (2–4). Pick the correct one.</legend>
            {options.map((value, i) => (
              <div key={i} className="flex items-center gap-2">
                <input
                  type="radio"
                  name="correct-answer"
                  className="size-5 accent-primary"
                  aria-label={`Answer ${i + 1} is correct`}
                  checked={correct === i}
                  onChange={() => setCorrect(i)}
                />
                <TextField
                  label={`Answer ${i + 1}`}
                  hideLabel
                  placeholder={i < 2 ? `Answer ${i + 1}` : `Answer ${i + 1} (optional)`}
                  maxLength={120}
                  containerClassName="flex-1"
                  value={value}
                  onChange={(e) => setOptions(options.map((o, j) => (j === i ? e.target.value : o)))}
                />
              </div>
            ))}
          </fieldset>
          <Button type="submit" size="sm" className="self-end" disabled={!valid} isLoading={add.isPending}>
            Add question
          </Button>
        </form>

        {questions.isPending ? (
          <Skeleton className="h-20 w-full" />
        ) : questions.isError ? (
          <p className="text-helper text-danger">Questions couldn’t be loaded.</p>
        ) : questions.data.length === 0 ? (
          <p className="text-body-sm text-ink-muted">No questions yet.</p>
        ) : (
          <ol className="flex flex-col gap-3">
            {questions.data.map((q, n) => (
              <li key={q.id} className="flex items-start gap-3 rounded-card bg-surface-muted p-3">
                <span className="text-label text-ink-muted">{n + 1}.</span>
                <div className="min-w-0 flex-1">
                  <p className="text-body-sm font-medium text-ink">{q.question}</p>
                  <ul className="mt-1 flex flex-col gap-0.5 text-helper text-ink-muted">
                    {q.options.map((o, i) => (
                      <li key={i} className={i === q.correctIndex ? 'inline-flex items-center gap-1 font-semibold text-success' : undefined}>
                        {i === q.correctIndex && <CheckCircle2 className="size-3.5" aria-label="Correct answer" />}
                        {o}
                      </li>
                    ))}
                  </ul>
                </div>
                <button
                  type="button"
                  aria-label="Delete question"
                  className={buttonStyles({ variant: 'ghost', size: 'icon-sm' })}
                  disabled={remove.isPending}
                  onClick={() => remove.mutate(q.id, { onError: (e) => toast.error('Couldn’t delete', describeAuthError(e)) })}
                >
                  <Trash2 className="size-4" aria-hidden="true" />
                </button>
              </li>
            ))}
          </ol>
        )}
      </div>
    </Dialog>
  )
}
