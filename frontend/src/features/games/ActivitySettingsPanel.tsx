import { ListPlus, Settings2 } from 'lucide-react'
import { useState } from 'react'
import { useToast } from '@/components/feedback/useToast'
import { Checkbox } from '@/components/forms/Checkbox'
import { SelectField } from '@/components/forms/SelectField'
import { Button } from '@/components/ui/Button'
import { Card, CardHeader } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { CustomQuestionsDialog } from './CustomQuestionsDialog'
import { useUpdateActivity } from './hooks'
import { activityInfo } from './labels'
import type { ActivitiesOverview, ActivitySettings } from './types'

/** Organizers: switch each activity on or off and configure it. Everything starts switched off. */
export function ActivitySettingsPanel({ eventId, overview }: { eventId: string; overview: ActivitiesOverview }) {
  const [questionsOpen, setQuestionsOpen] = useState(false)
  return (
    <Card>
      <CardHeader
        icon={<Settings2 aria-hidden="true" />}
        title="Set up activities"
        description="Every activity is optional and only visible to participants once you switch it on."
      />
      <ul className="mt-4 flex flex-col divide-y divide-border">
        {overview.activities.map((a) => (
          <li key={a.settings.activity} className="py-4 first:pt-0 last:pb-0">
            <ActivityRow
              // Remount after saves so the form starts from the stored values.
              key={JSON.stringify(a.settings)}
              eventId={eventId}
              settings={a.settings}
              overview={overview}
              onEditQuestions={() => setQuestionsOpen(true)}
            />
          </li>
        ))}
      </ul>
      <CustomQuestionsDialog eventId={eventId} open={questionsOpen} onClose={() => setQuestionsOpen(false)} />
    </Card>
  )
}

function ActivityRow({
  eventId,
  settings,
  overview,
  onEditQuestions,
}: {
  eventId: string
  settings: ActivitySettings
  overview: ActivitiesOverview
  onEditQuestions: () => void
}) {
  const toast = useToast()
  const update = useUpdateActivity(eventId)
  const [form, setForm] = useState(settings)
  const info = activityInfo[settings.activity]
  const dirty = JSON.stringify(form) !== JSON.stringify(settings)
  const hasLeaderboard = settings.activity === 'TRIVIA' || settings.activity === 'EMOJI' || settings.activity === 'DAILY_CHALLENGE'

  const toggleSet = (key: string, on: boolean) =>
    setForm((f) => ({ ...f, questionSets: on ? [...f.questionSets, key] : f.questionSets.filter((s) => s !== key) }))

  const save = () =>
    update.mutate(
      {
        activity: settings.activity,
        input: {
          enabled: form.enabled,
          leaderboardEnabled: form.leaderboardEnabled,
          allowAnonymous: form.allowAnonymous,
          maxAttempts: form.maxAttempts,
          questionCount: form.questionCount,
          questionSets: settings.activity === 'TRIVIA' ? form.questionSets : undefined,
        },
      },
      {
        onSuccess: () => toast.success(`${info.title} saved`),
        onError: (e) => toast.error('Couldn’t save', describeAuthError(e)),
      },
    )

  return (
    <div className="flex flex-col gap-3">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <Checkbox
          label={
            <span className="font-semibold">
              <span aria-hidden="true">{info.emoji} </span>
              {info.title}
            </span>
          }
          description={info.description}
          checked={form.enabled}
          onChange={(e) => setForm({ ...form, enabled: e.target.checked })}
        />
        <Button size="sm" disabled={!dirty || (settings.activity === 'TRIVIA' && form.questionSets.length === 0)} isLoading={update.isPending} onClick={save}>
          Save
        </Button>
      </div>
      {form.enabled && (
        <div className="ml-8 flex flex-col gap-3">
          {hasLeaderboard && (
            <Checkbox label="Show a leaderboard" checked={form.leaderboardEnabled} onChange={(e) => setForm({ ...form, leaderboardEnabled: e.target.checked })} />
          )}
          {settings.activity === 'GREETING_CARDS' && (
            <Checkbox
              label="Allow anonymous cards"
              description="The recipient won’t see who sent it."
              checked={form.allowAnonymous}
              onChange={(e) => setForm({ ...form, allowAnonymous: e.target.checked })}
            />
          )}
          {settings.activity === 'TRIVIA' && (
            <>
              <div className="grid gap-3 sm:grid-cols-2">
                <SelectField
                  label="Attempts per person"
                  value={String(form.maxAttempts)}
                  options={[1, 2, 3, 5, 10].map((n) => ({ value: String(n), label: String(n) }))}
                  onChange={(e) => setForm({ ...form, maxAttempts: Number(e.target.value) })}
                />
                <SelectField
                  label="Questions per attempt"
                  value={String(form.questionCount)}
                  options={[5, 10, 15, 20].map((n) => ({ value: String(n), label: String(n) }))}
                  onChange={(e) => setForm({ ...form, questionCount: Number(e.target.value) })}
                />
              </div>
              <fieldset className="flex flex-col gap-1">
                <legend className="mb-1 text-label text-ink">Question sets</legend>
                {overview.triviaSets.map((set) => (
                  <Checkbox
                    key={set.key}
                    label={`${set.label} (${set.questions})`}
                    description={set.description}
                    checked={form.questionSets.includes(set.key)}
                    onChange={(e) => toggleSet(set.key, e.target.checked)}
                  />
                ))}
              </fieldset>
              <Button variant="outline" size="sm" className="self-start" leftIcon={<ListPlus aria-hidden="true" />} onClick={onEditQuestions}>
                Write your own questions
              </Button>
            </>
          )}
        </div>
      )}
    </div>
  )
}
