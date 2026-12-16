import { Ban, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { useToast } from '@/components/feedback/useToast'
import { Checkbox } from '@/components/forms/Checkbox'
import { SelectField } from '@/components/forms/SelectField'
import { TextareaField } from '@/components/forms/TextareaField'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { Card, CardHeader } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { useParticipants } from '@/features/participants/hooks'
import { useAddExclusion, useRemoveExclusion } from './hooks'
import type { MatchingConfiguration } from './types'

/** "X must not draw Y" rules, chosen from the event's confirmed participants. */
export function ExclusionsCard({ eventId, config }: { eventId: string; config: MatchingConfiguration }) {
  const toast = useToast()
  const [giver, setGiver] = useState('')
  const [receiver, setReceiver] = useState('')
  const [mutual, setMutual] = useState(true)
  const [reason, setReason] = useState('')
  const people = useParticipants(eventId, { status: 'APPROVED', search: '', page: 0, size: 100 }, config.editable)
  const add = useAddExclusion(eventId)
  const remove = useRemoveExclusion(eventId)
  const options = (people.data?.items ?? []).map((p) => ({ value: p.userId, label: p.name }))

  const submit = () =>
    add.mutate(
      { giverUserId: giver, receiverUserId: receiver, mutual, reason: reason.trim() || undefined },
      {
        onSuccess: () => {
          toast.success('Exclusion added')
          setGiver('')
          setReceiver('')
          setReason('')
          setMutual(true)
        },
      },
    )

  return (
    <Card>
      <CardHeader
        icon={<Ban aria-hidden="true" />}
        title="Exclusions"
        description="People who must not draw each other — partners, housemates, last year’s pair. Keep them few: every exclusion makes a valid draw harder."
      />

      {config.exclusions.length === 0 ? (
        <p className="text-body-sm text-ink-muted">No exclusions yet.</p>
      ) : (
        <ul className="flex flex-col divide-y divide-border">
          {config.exclusions.map((e) => (
            <li key={e.id} className="flex flex-wrap items-center gap-2 py-2">
              <span className="min-w-0 flex-1 text-body-sm text-ink">
                <strong className="font-semibold">{e.giverName}</strong> {e.mutual ? '↔' : '→'} <strong className="font-semibold">{e.receiverName}</strong>
                {e.reason && <span className="block text-helper text-ink-muted">{e.reason}</span>}
              </span>
              <Badge tone={e.mutual ? 'neutral' : 'info'}>{e.mutual ? 'Both ways' : 'One way'}</Badge>
              {config.editable && (
                <Button
                  size="sm"
                  variant="ghost"
                  aria-label={`Remove exclusion between ${e.giverName} and ${e.receiverName}`}
                  leftIcon={<Trash2 aria-hidden="true" />}
                  isLoading={remove.isPending && remove.variables === e.id}
                  onClick={() => remove.mutate(e.id, { onError: (err) => toast.error(describeAuthError(err)) })}
                >
                  Remove
                </Button>
              )}
            </li>
          ))}
        </ul>
      )}

      {config.editable && (
        <div className="mt-5 flex flex-col gap-3 border-t border-border pt-4">
          {add.isError && (
            <Alert tone="danger" title="The exclusion couldn’t be added">
              {describeAuthError(add.error)}
            </Alert>
          )}
          <div className="grid gap-3 sm:grid-cols-2">
            <SelectField
              label="This person"
              placeholder={people.isPending ? 'Loading participants…' : 'Choose a participant'}
              options={options}
              value={giver}
              onChange={(e) => setGiver(e.target.value)}
            />
            <SelectField
              label="must not draw"
              placeholder="Choose a participant"
              options={options.filter((o) => o.value !== giver)}
              value={receiver}
              onChange={(e) => setReceiver(e.target.value)}
            />
          </div>
          <Checkbox label="Both ways" description="Neither of them can draw the other." checked={mutual} onChange={(e) => setMutual(e.target.checked)} />
          <TextareaField label="Note for organizers" optional rows={2} maxLength={200} showCount value={reason} onChange={(e) => setReason(e.target.value)} />
          <div className="flex justify-end">
            <Button disabled={!giver || !receiver || giver === receiver} isLoading={add.isPending} onClick={submit}>
              Add exclusion
            </Button>
          </div>
        </div>
      )}
    </Card>
  )
}
