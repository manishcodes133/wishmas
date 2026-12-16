import { Lock } from 'lucide-react'
import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonCard } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { Checkbox } from '@/components/forms/Checkbox'
import { SelectField } from '@/components/forms/SelectField'
import { PageHeader } from '@/components/layout/PageHeader'
import { Button } from '@/components/ui/Button'
import { Card, CardHeader } from '@/components/ui/Card'
import { useNotificationPreferences, useUpdatePreferences } from './hooks'
import type { NotificationPreferences, ReminderFrequency } from './types'

const frequencyOptions: { value: ReminderFrequency; label: string }[] = [
  { value: 'NORMAL', label: 'Normal: every scheduled reminder' },
  { value: 'MINIMAL', label: 'Minimal: only the final reminder before each deadline' },
  { value: 'OFF', label: 'Off: no reminders' },
]

/** Notification preferences: global channel switches, reminder frequency and per-category channels. */
export function NotificationSettingsPage() {
  const { data, isPending, isError, error, refetch } = useNotificationPreferences()
  return (
    <div className="flex flex-col gap-6">
      <PageHeader
        title="Notification settings"
        description="Choose how Wishmas keeps you posted."
        breadcrumbs={[{ label: 'Notifications', to: '/app/notifications' }, { label: 'Settings' }]}
      />
      {isPending ? (
        <SkeletonCard />
      ) : isError ? (
        <ErrorState title="We couldn’t load your preferences" error={error} onRetry={() => void refetch()} />
      ) : (
        // Re-mounted after each save so the form starts from the stored values.
        <PreferencesForm key={JSON.stringify(data)} initial={data} />
      )}
    </div>
  )
}

function PreferencesForm({ initial }: { initial: NotificationPreferences }) {
  const [form, setForm] = useState(initial)
  const update = useUpdatePreferences()
  const toast = useToast()
  const dirty = JSON.stringify(form) !== JSON.stringify(initial)

  const setCategory = (category: string, channel: 'email' | 'inApp', value: boolean) =>
    setForm((f) => ({ ...f, categories: f.categories.map((c) => (c.category === category ? { ...c, [channel]: value } : c)) }))

  const save = () =>
    update.mutate(
      {
        emailEnabled: form.emailEnabled,
        inAppEnabled: form.inAppEnabled,
        reminderFrequency: form.reminderFrequency,
        categories: form.categories.filter((c) => !c.mandatory).map(({ category, email, inApp }) => ({ category, email, inApp })),
      },
      {
        onSuccess: () => toast.success('Notification settings saved'),
        onError: () => toast.error('Couldn’t save your settings'),
      },
    )

  return (
    <form
      className="flex flex-col gap-6"
      onSubmit={(e) => {
        e.preventDefault()
        save()
      }}
    >
      <Card>
        <CardHeader title="Channels" description="Turn a channel off to stop everything optional sent through it." />
        <div className="mt-4 flex flex-col gap-2">
          <Checkbox
            label="E-mail notifications"
            description="Sent to your verified e-mail address."
            checked={form.emailEnabled}
            onChange={(e) => setForm({ ...form, emailEnabled: e.target.checked })}
          />
          <Checkbox
            label="In-app notifications"
            description="Shown in the bell and the notification center."
            checked={form.inAppEnabled}
            onChange={(e) => setForm({ ...form, inAppEnabled: e.target.checked })}
          />
        </div>
        <SelectField
          containerClassName="mt-4 max-w-md"
          label="Reminder frequency"
          value={form.reminderFrequency}
          options={frequencyOptions}
          onChange={(e) => setForm({ ...form, reminderFrequency: e.target.value as ReminderFrequency })}
        />
      </Card>

      <Card>
        <CardHeader title="Categories" description="Pick the channels for each kind of update." />
        <div className="mt-4 overflow-x-auto">
          <table className="w-full min-w-md text-left text-body-sm">
            <thead>
              <tr className="border-b border-border text-label text-ink-muted">
                <th scope="col" className="py-2 pr-4 font-medium">Category</th>
                <th scope="col" className="w-24 py-2 text-center font-medium">E-mail</th>
                <th scope="col" className="w-24 py-2 text-center font-medium">In-app</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {form.categories.map((c) => (
                <tr key={c.category}>
                  <th scope="row" className="py-3 pr-4 font-normal text-ink">
                    <span className="flex items-center gap-2">
                      {c.label}
                      {c.mandatory && (
                        <span className="inline-flex items-center gap-1 text-caption text-ink-subtle">
                          <Lock className="size-3.5" aria-hidden="true" />
                          Always on
                        </span>
                      )}
                    </span>
                  </th>
                  {(['email', 'inApp'] as const).map((channel) => (
                    <td key={channel} className="py-3 text-center">
                      <input
                        type="checkbox"
                        className="size-5 accent-primary disabled:cursor-not-allowed disabled:opacity-60"
                        aria-label={`${c.label}: ${channel === 'email' ? 'e-mail' : 'in-app'}`}
                        checked={c.mandatory || c[channel]}
                        disabled={c.mandatory || (channel === 'email' ? !form.emailEnabled : !form.inAppEnabled)}
                        onChange={(e) => setCategory(c.category, channel, e.target.checked)}
                      />
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <p className="mt-3 text-helper text-ink-muted">
          Account and security messages are always sent. Reminders follow the frequency above.
        </p>
      </Card>

      {!form.emailEnabled && !form.inAppEnabled && (
        <Alert tone="warning" title="All optional notifications are off">
          You’ll only receive account and security messages.
        </Alert>
      )}

      <div className="flex justify-end gap-2">
        <Button type="button" variant="ghost" disabled={!dirty || update.isPending} onClick={() => setForm(initial)}>
          Reset
        </Button>
        <Button type="submit" disabled={!dirty} isLoading={update.isPending}>
          Save settings
        </Button>
      </div>
    </form>
  )
}
