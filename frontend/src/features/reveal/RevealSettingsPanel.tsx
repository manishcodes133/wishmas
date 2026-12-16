import { Settings2, Sparkles } from 'lucide-react'
import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { useToast } from '@/components/feedback/useToast'
import { Checkbox } from '@/components/forms/Checkbox'
import { DateTimeField } from '@/components/forms/DateTimeField'
import { SelectField } from '@/components/forms/SelectField'
import { TextareaField } from '@/components/forms/TextareaField'
import { ConfirmDialog } from '@/components/overlay/ConfirmDialog'
import { Button } from '@/components/ui/Button'
import { Card, CardHeader } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { ApiClientError } from '@/services/apiClient'
import { useRevealNow, useUpdateRevealSettings } from './hooks'
import { instantToLocal, postRevealChatOptions } from './labels'
import type { PostRevealChat, RevealOrganizerView, UpdateRevealSettings } from './types'

const MESSAGE_MAX = 1000

/** Organizers: guessing, reveal date and mode, reveal message, post-reveal behaviour, manual reveal. */
export function RevealSettingsPanel({
  eventId,
  organizer,
  timeZone,
  revealed,
}: {
  eventId: string
  organizer: RevealOrganizerView
  timeZone: string
  revealed: boolean
}) {
  return (
    <div className="flex flex-col gap-4">
      {!revealed && <RevealNowCard eventId={eventId} organizer={organizer} />}
      <SettingsForm
        // Remount after saves so the form starts from the stored values.
        key={JSON.stringify(organizer.settings)}
        eventId={eventId}
        organizer={organizer}
        timeZone={timeZone}
        revealed={revealed}
      />
    </div>
  )
}

function RevealNowCard({ eventId, organizer }: { eventId: string; organizer: RevealOrganizerView }) {
  const toast = useToast()
  const reveal = useRevealNow(eventId)
  const [confirming, setConfirming] = useState(false)
  const stats = organizer.stats
  return (
    <Card>
      <CardHeader
        icon={<Sparkles aria-hidden="true" />}
        title="Reveal now"
        description="Reveal every Secret Santa at once. Each participant sees only their own Santa. This completes the event and can’t be undone."
        action={
          <Button disabled={!organizer.canReveal} onClick={() => setConfirming(true)}>
            Reveal now
          </Button>
        }
      />
      {organizer.revealBlockedReason && (
        <p className="mt-3 text-body-sm text-ink-muted">{organizer.revealBlockedReason}</p>
      )}
      {stats && (
        <p className="mt-3 text-body-sm text-ink-muted">
          {stats.participants} matched participants · {stats.guessers} have guessed · {stats.giftsDelivered} gifts delivered
        </p>
      )}
      <ConfirmDialog
        open={confirming}
        onClose={() => setConfirming(false)}
        onConfirm={() =>
          reveal.mutate(undefined, {
            onSuccess: () => {
              toast.success('Revealed!', 'Participants have been notified.')
              setConfirming(false)
            },
            onError: (e) => {
              toast.error('Couldn’t reveal', describeAuthError(e))
              setConfirming(false)
            },
          })
        }
        title="Reveal all Secret Santas now?"
        description="Guessing closes, every participant learns who their Santa was, and the event is completed. This can’t be undone."
        confirmLabel="Reveal now"
        isPending={reveal.isPending}
      />
    </Card>
  )
}

function SettingsForm({
  eventId,
  organizer,
  timeZone,
  revealed,
}: {
  eventId: string
  organizer: RevealOrganizerView
  timeZone: string
  revealed: boolean
}) {
  const toast = useToast()
  const update = useUpdateRevealSettings(eventId)
  const s = organizer.settings
  const initial: UpdateRevealSettings = {
    guessingEnabled: s.guessingEnabled,
    maxGuesses: s.maxGuesses,
    guessDeadline: instantToLocal(s.guessDeadline, timeZone) || null,
    autoReveal: s.autoReveal,
    revealAt: instantToLocal(s.revealAt, timeZone) || null,
    revealMessage: s.revealMessage ?? null,
    postRevealChat: s.postRevealChat,
    giftUpdatesAfterReveal: s.giftUpdatesAfterReveal,
    archiveAfterDays: s.archiveAfterDays ?? null,
  }
  const [form, setForm] = useState(initial)
  const dirty = JSON.stringify(form) !== JSON.stringify(initial)
  const disabled = !organizer.canEdit
  const errors: Record<string, string | undefined> = Object.fromEntries(
    (update.error instanceof ApiClientError ? update.error.fieldErrors : []).map((f) => [f.field, f.message]),
  )
  const set = <K extends keyof UpdateRevealSettings>(key: K, value: UpdateRevealSettings[K]) => setForm((f) => ({ ...f, [key]: value }))

  const save = () =>
    update.mutate(
      { ...form, revealMessage: form.revealMessage?.trim() ? form.revealMessage : null },
      {
        onSuccess: () => toast.success('Reveal settings saved'),
        onError: (e) => toast.error('Couldn’t save', describeAuthError(e)),
      },
    )

  return (
    <Card>
      <CardHeader
        icon={<Settings2 aria-hidden="true" />}
        title="Reveal settings"
        description={`Times are in the event’s time zone (${timeZone.replaceAll('_', ' ')}).`}
        action={
          <Button size="sm" disabled={!dirty || disabled} isLoading={update.isPending} onClick={save}>
            Save
          </Button>
        }
      />
      <div className="mt-4 flex flex-col gap-5">
        {!revealed && (
          <>
            <fieldset className="flex flex-col gap-3" disabled={disabled}>
              <legend className="mb-1 text-subheading text-ink">The reveal</legend>
              <Checkbox
                label="Reveal automatically at the reveal date"
                description="Otherwise nothing happens until an organizer presses “Reveal now”."
                checked={form.autoReveal}
                onChange={(e) => set('autoReveal', e.target.checked)}
              />
              <DateTimeField
                label="Reveal date"
                optional={!form.autoReveal}
                value={form.revealAt ?? ''}
                error={errors.revealAt}
                hint="Must be on or after the gift exchange."
                onChange={(e) => set('revealAt', e.target.value || null)}
              />
            </fieldset>
            <fieldset className="flex flex-col gap-3" disabled={disabled}>
              <legend className="mb-1 text-subheading text-ink">Guess your Santa</legend>
              <Checkbox
                label="Let participants guess who their Santa is"
                description="Guesses are private; only the guesser learns at the reveal whether they were right."
                checked={form.guessingEnabled}
                onChange={(e) => set('guessingEnabled', e.target.checked)}
              />
              {form.guessingEnabled && (
                <div className="grid gap-3 sm:grid-cols-2">
                  <SelectField
                    label="Guesses per participant"
                    value={String(form.maxGuesses)}
                    options={[1, 2, 3, 4, 5].map((n) => ({ value: String(n), label: String(n) }))}
                    onChange={(e) => set('maxGuesses', Number(e.target.value))}
                  />
                  <DateTimeField
                    label="Guessing closes"
                    optional
                    value={form.guessDeadline ?? ''}
                    error={errors.guessDeadline}
                    hint="Leave empty to close at the reveal."
                    onChange={(e) => set('guessDeadline', e.target.value || null)}
                  />
                </div>
              )}
            </fieldset>
          </>
        )}
        <fieldset className="flex flex-col gap-3" disabled={disabled}>
          <legend className="mb-1 text-subheading text-ink">After the reveal</legend>
          <TextareaField
            label="Reveal message"
            optional
            showCount
            maxLength={MESSAGE_MAX}
            rows={3}
            value={form.revealMessage ?? ''}
            error={errors.revealMessage}
            hint="Shown to everyone with their reveal."
            onChange={(e) => set('revealMessage', e.target.value)}
          />
          <SelectField
            label="Chat after the reveal"
            value={form.postRevealChat}
            options={postRevealChatOptions.map((o) => ({ value: o.value, label: o.label }))}
            hint={postRevealChatOptions.find((o) => o.value === form.postRevealChat)?.description}
            onChange={(e) => set('postRevealChat', e.target.value as PostRevealChat)}
          />
          <Checkbox
            label="Keep gift tracking open after the reveal"
            description="Santas can still update gifts and recipients can confirm them."
            checked={form.giftUpdatesAfterReveal}
            onChange={(e) => set('giftUpdatesAfterReveal', e.target.checked)}
          />
          <SelectField
            label="Archive the event"
            value={form.archiveAfterDays == null ? '' : String(form.archiveAfterDays)}
            options={[
              { value: '', label: 'Never' },
              ...[...new Set([7, 14, 30, 60, 90, ...(s.archiveAfterDays ? [s.archiveAfterDays] : [])])]
                .sort((a, b) => a - b)
                .map((n) => ({ value: String(n), label: `${n} days after the reveal` })),
            ]}
            hint="Archived events are kept, but chat and gift tracking become read-only."
            error={errors.archiveAfterDays}
            onChange={(e) => set('archiveAfterDays', e.target.value ? Number(e.target.value) : null)}
          />
        </fieldset>
        {disabled && <Alert tone="info">These settings can’t be changed right now.</Alert>}
      </div>
    </Card>
  )
}
