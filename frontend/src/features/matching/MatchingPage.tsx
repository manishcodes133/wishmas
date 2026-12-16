import { CheckCircle2, History, Shuffle, Sparkles, TriangleAlert } from 'lucide-react'
import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { Skeleton } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { Checkbox } from '@/components/forms/Checkbox'
import { TextareaField } from '@/components/forms/TextareaField'
import { Dialog } from '@/components/overlay/Dialog'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { Card, CardHeader } from '@/components/ui/Card'
import { StatCard } from '@/components/ui/StatCard'
import { describeAuthError } from '@/features/auth/errors'
import { useCurrentEvent } from '@/features/events/useCurrentEvent'
import { ExclusionsCard } from './ExclusionsCard'
import { useExecuteMatching, useMatchingConfiguration, useMatchingStatus, useUpdateMatchingConfiguration, useValidateMatching } from './hooks'
import { auditLabels } from './labels'
import type { Readiness } from './types'

const dateTime = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' })

/** Organizers: rules, exclusions, readiness, the draw itself and its audit trail. Never shows who drew whom. */
export function MatchingPage() {
  const event = useCurrentEvent()
  const toast = useToast()
  const status = useMatchingStatus(event.id)
  const config = useMatchingConfiguration(event.id)
  const updateConfig = useUpdateMatchingConfiguration(event.id)
  const validate = useValidateMatching(event.id)
  const execute = useExecuteMatching(event.id)
  const [confirming, setConfirming] = useState<'run' | 'rematch' | null>(null)
  const [reason, setReason] = useState('')
  const [understood, setUnderstood] = useState(false)

  if (!event.permissions.isOrganizer) {
    return <EmptyState title="Organizers only" description="Only the event’s organizers can manage the matching." />
  }
  if (status.isPending || config.isPending) {
    return (
      <div aria-busy="true" className="flex flex-col gap-4">
        <Skeleton className="h-28 w-full" />
        <Skeleton className="h-48 w-full" />
      </div>
    )
  }
  if (status.isError || config.isError) {
    return <ErrorState title="We couldn’t load the matching" error={status.error ?? config.error} onRetry={() => void Promise.all([status.refetch(), config.refetch()])} />
  }

  const s = status.data
  const c = config.data
  const readiness: Readiness | null = validate.data ?? s.readiness

  const closeDialog = () => {
    if (execute.isPending) return
    setConfirming(null)
    setReason('')
    setUnderstood(false)
    execute.reset()
  }

  const run = () =>
    execute.mutate(confirming === 'rematch' ? { rematch: true, reason: reason.trim() } : { rematch: false }, {
      onSuccess: () => {
        toast.success(confirming === 'rematch' ? 'The matching was redone' : 'Everyone has their Secret Santa assignment')
        validate.reset()
        closeDialog()
      },
    })

  return (
    <div className="flex flex-col gap-6">
      {s.matched ? (
        <Alert tone="success" title={`Matched${s.runNumber && s.runNumber > 1 ? ` (draw ${s.runNumber})` : ''}`}>
          {s.participantCount} participants were matched on {dateTime.format(new Date(s.matchedAt!))}. Each one can now see only whom they give to —
          nobody, organizers included, can see the full list.
        </Alert>
      ) : (
        <Alert tone="info" title="How the draw works">
          When registration is closed, run the matching once. Every confirmed participant gets exactly one recipient, nobody draws themselves and your
          exclusions are respected. The result is private: you’ll see that it worked, not who drew whom.
        </Alert>
      )}

      <div className="grid gap-4 sm:grid-cols-3">
        <StatCard label="Confirmed participants" value={readiness?.eligibleParticipants ?? null} description={readiness ? `At least ${readiness.minimumParticipants} needed` : undefined} />
        <StatCard label="Awaiting approval" value={readiness?.pendingApprovals ?? null} description="Not included in the draw" />
        <StatCard label="Exclusions" value={c.exclusions.length} />
      </div>

      {!s.matched && readiness && (
        <Card>
          <CardHeader
            icon={readiness.ready ? <CheckCircle2 aria-hidden="true" /> : <TriangleAlert aria-hidden="true" />}
            title={readiness.ready ? 'Ready to match' : 'Not ready yet'}
            description={validate.data ? 'Checked just now, including a trial draw that was not saved.' : 'Run a check to also test your exclusions with a trial draw.'}
          />
          {readiness.issues.length > 0 && (
            <ul className="flex flex-col gap-2">
              {readiness.issues.map((issue) => (
                <li key={issue.code + issue.message} className="flex items-start gap-2 text-body-sm">
                  <Badge tone={issue.blocking ? 'danger' : 'warning'}>{issue.blocking ? 'Blocking' : 'Note'}</Badge>
                  <span className="text-ink">{issue.message}</span>
                </li>
              ))}
            </ul>
          )}
          {validate.isError && (
            <Alert tone="danger" className="mt-3" title="The check failed">
              {describeAuthError(validate.error)}
            </Alert>
          )}
          <div className="mt-5 flex flex-wrap justify-end gap-2">
            <Button variant="outline" isLoading={validate.isPending} onClick={() => validate.mutate()}>
              Check readiness
            </Button>
            <Button leftIcon={<Shuffle aria-hidden="true" />} disabled={!s.canExecute || !readiness.ready} onClick={() => setConfirming('run')}>
              Run matching
            </Button>
          </div>
        </Card>
      )}

      <Card>
        <CardHeader icon={<Sparkles aria-hidden="true" />} title="Rules" description={c.editable ? 'Used by the next draw.' : 'Rules can’t be changed at this stage.'} />
        {updateConfig.isError && (
          <Alert tone="danger" className="mb-3" title="The rules couldn’t be saved">
            {describeAuthError(updateConfig.error)}
          </Alert>
        )}
        <Checkbox
          label="No swaps"
          description="Two people never draw each other (needs at least 3 participants)."
          checked={c.preventReciprocalPairs}
          disabled={!c.editable || updateConfig.isPending}
          onChange={(e) => updateConfig.mutate({ preventReciprocalPairs: e.target.checked, useHistoricalExclusions: c.useHistoricalExclusions })}
        />
        <Checkbox
          label="Avoid previous pairs"
          description="Nobody draws the person they drew in another event of this organization."
          checked={c.useHistoricalExclusions}
          disabled={!c.editable || updateConfig.isPending}
          onChange={(e) => updateConfig.mutate({ preventReciprocalPairs: c.preventReciprocalPairs, useHistoricalExclusions: e.target.checked })}
        />
      </Card>

      <ExclusionsCard eventId={event.id} config={c} />

      {s.canRematch && (
        <Card>
          <CardHeader
            icon={<Shuffle aria-hidden="true" />}
            title="Redo the matching"
            description="Owner only. Everyone gets a new recipient, which undoes any shopping already done. Use it only when something went wrong."
          />
          <div className="flex justify-end">
            <Button variant="danger" onClick={() => setConfirming('rematch')}>
              Redo matching…
            </Button>
          </div>
        </Card>
      )}

      {s.audit.length > 0 && (
        <Card>
          <CardHeader icon={<History aria-hidden="true" />} title="Matching history" description="Who changed what. Assignments are never recorded here." />
          <ul className="flex flex-col divide-y divide-border">
            {s.audit.map((a, i) => (
              <li key={`${a.at}-${i}`} className="flex flex-wrap items-baseline gap-x-3 gap-y-1 py-2 text-body-sm">
                <span className="font-semibold text-ink">{auditLabels[a.action] ?? a.action}</span>
                <span className="text-ink-muted">{a.actor}</span>
                {a.details && <span className="min-w-0 flex-1 text-ink-muted">{a.details}</span>}
                <time className="ml-auto text-helper text-ink-muted" dateTime={a.at}>
                  {dateTime.format(new Date(a.at))}
                </time>
              </li>
            ))}
          </ul>
        </Card>
      )}

      <Dialog
        open={confirming !== null}
        onClose={closeDialog}
        title={confirming === 'rematch' ? 'Redo the matching?' : 'Run the matching?'}
        description={
          confirming === 'rematch'
            ? 'Every current assignment is replaced. Participants will see their new recipient the next time they look.'
            : `${readiness?.eligibleParticipants ?? 0} confirmed participants will be matched and the event becomes active. People awaiting approval are left out.`
        }
        footer={
          <>
            <Button variant="ghost" onClick={closeDialog} disabled={execute.isPending}>
              Cancel
            </Button>
            <Button
              variant={confirming === 'rematch' ? 'danger' : 'primary'}
              isLoading={execute.isPending}
              disabled={confirming === 'rematch' && (!understood || reason.trim().length < 5)}
              onClick={run}
            >
              {confirming === 'rematch' ? 'Redo matching' : 'Run matching'}
            </Button>
          </>
        }
      >
        <div className="flex flex-col gap-3">
          {execute.isError && (
            <Alert tone="danger" title="The matching didn’t run">
              {describeAuthError(execute.error)}
            </Alert>
          )}
          {confirming === 'rematch' && (
            <>
              <TextareaField label="Why is it being redone?" required rows={3} maxLength={300} showCount value={reason} onChange={(e) => setReason(e.target.value)} />
              <Checkbox label="I understand everyone gets a new recipient" checked={understood} onChange={(e) => setUnderstood(e.target.checked)} />
            </>
          )}
        </div>
      </Dialog>
    </div>
  )
}
