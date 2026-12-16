import { Ticket } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { FestiveBackdrop } from '@/components/festive/Ornaments'
import { TextField } from '@/components/forms/TextField'
import { Button } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'
import { parseWishmasLink } from './joinLinks'

/** Public page: paste an invitation or event join link received outside e-mail. */
export function JoinWithLinkPage() {
  useDocumentTitle('Join with a link')
  const navigate = useNavigate()
  const [value, setValue] = useState('')
  const [error, setError] = useState<string>()

  function submit(e: FormEvent) {
    e.preventDefault()
    const target = parseWishmasLink(value)
    if (!target) {
      setError('That doesn’t look like a Wishmas invitation or join link. Paste the whole link you received.')
      return
    }
    navigate(target)
  }

  return (
    <section className="relative overflow-hidden">
      <FestiveBackdrop className="opacity-50" />
      <div className="container-page relative flex justify-center py-16 sm:py-24">
        <Card padding="lg" className="w-full max-w-md">
          <span className="mx-auto mb-5 flex size-14 items-center justify-center rounded-full bg-secondary-soft text-primary ring-8 ring-primary-soft">
            <Ticket className="size-6" aria-hidden="true" />
          </span>
          <h1 className="text-center text-title text-ink">Join with a link</h1>
          <p className="mt-3 text-center text-body text-ink-muted">
            Paste the invitation or event link an organizer sent you. Invitations by e-mail can be opened straight from the e-mail.
          </p>
          <form className="mt-6 space-y-4" onSubmit={submit} noValidate>
            <TextField
              label="Invitation or join link"
              autoComplete="off"
              spellCheck={false}
              value={value}
              error={error}
              onChange={(e) => {
                setValue(e.target.value)
                setError(undefined)
              }}
            />
            <Button type="submit" fullWidth>
              Continue
            </Button>
          </form>
        </Card>
      </div>
    </section>
  )
}
