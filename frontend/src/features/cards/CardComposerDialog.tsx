import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { useToast } from '@/components/feedback/useToast'
import { Checkbox } from '@/components/forms/Checkbox'
import { SelectField } from '@/components/forms/SelectField'
import { TextField } from '@/components/forms/TextField'
import { TextareaField } from '@/components/forms/TextareaField'
import { Dialog } from '@/components/overlay/Dialog'
import { Button } from '@/components/ui/Button'
import { cn } from '@/lib/cn'
import { describeAuthError } from '@/features/auth/errors'
import { CardArt } from './CardArt'
import { cardDesigns } from './designs'
import { useRecipients, useSendCard } from './hooks'
import type { CardSettings } from './types'

/** Pick a design, a recipient and write a message; send now or schedule. No free-form design editor. */
export function CardComposerDialog({ eventId, settings, open, onClose }: { eventId: string; settings: CardSettings; open: boolean; onClose: () => void }) {
  const toast = useToast()
  const recipients = useRecipients(eventId, open)
  const send = useSendCard(eventId)
  const [template, setTemplate] = useState(settings.templates[0]?.key ?? 'SNOWY_NIGHT')
  const [recipient, setRecipient] = useState('')
  const [message, setMessage] = useState('')
  const [anonymous, setAnonymous] = useState(false)
  const [schedule, setSchedule] = useState(false)
  const [when, setWhen] = useState('')
  const scheduledAt = schedule && when ? new Date(when) : null
  const validTime = !schedule || (scheduledAt !== null && !Number.isNaN(scheduledAt.getTime()))
  const canSend = !!recipient && !!message.trim() && validTime

  const close = () => {
    if (send.isPending) return
    send.reset()
    onClose()
  }

  const submit = () =>
    send.mutate(
      {
        recipientUserId: recipient,
        template,
        message: message.trim(),
        anonymous: settings.allowAnonymous && anonymous,
        deliverAt: scheduledAt ? scheduledAt.toISOString() : null,
      },
      {
        onSuccess: () => {
          toast.success(scheduledAt ? 'Card scheduled' : 'Card sent')
          setMessage('')
          setRecipient('')
          setAnonymous(false)
          setSchedule(false)
          setWhen('')
          onClose()
        },
      },
    )

  const recipientName = recipients.data?.find((r) => r.userId === recipient)?.displayName

  return (
    <Dialog
      open={open}
      onClose={close}
      size="lg"
      title="Send a Christmas card"
      footer={
        <>
          <Button variant="ghost" onClick={close} disabled={send.isPending}>
            Cancel
          </Button>
          <Button disabled={!canSend} isLoading={send.isPending} onClick={submit}>
            {schedule ? 'Schedule card' : 'Send card'}
          </Button>
        </>
      }
    >
      <div className="grid gap-5 md:grid-cols-[1fr_14rem]">
        <div className="flex flex-col gap-4">
          {send.isError && (
            <Alert tone="danger" title="The card wasn’t sent">
              {describeAuthError(send.error)}
            </Alert>
          )}
          <fieldset>
            <legend className="mb-2 text-label text-ink">Design</legend>
            <div className="grid grid-cols-4 gap-2">
              {settings.templates.map((t) => {
                const d = cardDesigns[t.key]
                return (
                  <label key={t.key} className="cursor-pointer">
                    <input type="radio" name="card-design" value={t.key} checked={template === t.key} onChange={() => setTemplate(t.key)} className="peer sr-only" />
                    <span
                      className={cn(
                        'flex aspect-square items-center justify-center rounded-control text-2xl ring-offset-2 transition peer-checked:ring-2 peer-checked:ring-primary peer-focus-visible:outline-2 peer-focus-visible:outline-focus',
                      )}
                      style={{ background: d?.background }}
                      title={t.label}
                    >
                      <span aria-hidden="true">{d?.emoji}</span>
                      <span className="sr-only">{t.label}</span>
                    </span>
                  </label>
                )
              })}
            </div>
          </fieldset>
          <SelectField
            label="To"
            placeholder={recipients.isPending ? 'Loading participants…' : 'Choose a participant'}
            disabled={recipients.isPending}
            options={(recipients.data ?? []).map((r) => ({ value: r.userId, label: r.displayName }))}
            value={recipient}
            error={recipients.isError ? describeAuthError(recipients.error) : undefined}
            onChange={(e) => setRecipient(e.target.value)}
          />
          <TextareaField label="Message" rows={5} maxLength={1000} showCount value={message} onChange={(e) => setMessage(e.target.value)} />
          {settings.allowAnonymous && (
            <Checkbox
              label="Send anonymously"
              description="They’ll see “From a secret well-wisher” instead of your name."
              checked={anonymous}
              onChange={(e) => setAnonymous(e.target.checked)}
            />
          )}
          <Checkbox label="Deliver later" checked={schedule} onChange={(e) => setSchedule(e.target.checked)} />
          {schedule && (
            <TextField
              label="Delivery time"
              type="datetime-local"
              hint="Your local time. At least 5 minutes from now, up to 60 days ahead."
              value={when}
              onChange={(e) => setWhen(e.target.value)}
            />
          )}
        </div>
        <div className="flex flex-col gap-2">
          <p className="text-label text-ink-muted">Preview</p>
          <CardArt template={template} message={message} signature={anonymous && settings.allowAnonymous ? 'a secret well-wisher' : 'you'} />
          {recipientName && <p className="text-helper text-ink-muted">To {recipientName}</p>}
        </div>
      </div>
    </Dialog>
  )
}
