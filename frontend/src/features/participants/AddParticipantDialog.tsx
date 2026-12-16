import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { useToast } from '@/components/feedback/useToast'
import { SelectField } from '@/components/forms/SelectField'
import { Dialog } from '@/components/overlay/Dialog'
import { Button } from '@/components/ui/Button'
import { describeAuthError } from '@/features/auth/errors'
import type { WishmasEvent } from '@/features/events/types'
import { useMembers } from '@/features/organizations/hooks'
import { useAddParticipant } from './hooks'

/** Organizers add an active member of the organization directly. The server re-checks membership and capacity. */
export function AddParticipantDialog({ open, onClose, event }: { open: boolean; onClose: () => void; event: WishmasEvent }) {
  const toast = useToast()
  const [page, setPage] = useState(0)
  const [userId, setUserId] = useState('')
  const members = useMembers(open ? event.organizationId : undefined, page, 100)
  const add = useAddParticipant(event.id)
  const options = (members.data?.items ?? []).filter((m) => m.status === 'ACTIVE').map((m) => ({ value: m.userId, label: m.displayName }))

  const close = () => {
    if (add.isPending) return
    setUserId('')
    add.reset()
    onClose()
  }

  return (
    <Dialog
      open={open}
      onClose={close}
      title="Add a member"
      description={`Adds them to ${event.name} straight away, without approval. They must be an active member of ${event.organizationName}.`}
      footer={
        <>
          <Button variant="ghost" onClick={close} disabled={add.isPending}>
            Cancel
          </Button>
          <Button
            disabled={!userId}
            isLoading={add.isPending}
            onClick={() =>
              add.mutate(userId, {
                onSuccess: (p) => {
                  toast.success(`${p.name} is taking part`)
                  close()
                },
              })
            }
          >
            Add
          </Button>
        </>
      }
    >
      <div className="flex flex-col gap-3">
        {add.isError && (
          <Alert tone="danger" title="They couldn’t be added">
            {describeAuthError(add.error)}
          </Alert>
        )}
        <SelectField
          label="Member"
          placeholder={members.isPending ? 'Loading members…' : 'Choose a member'}
          options={options}
          value={userId}
          onChange={(e) => setUserId(e.target.value)}
        />
        {members.data && members.data.totalPages > 1 && (
          <div className="flex justify-between text-body-sm">
            <Button size="sm" variant="ghost" disabled={page === 0} onClick={() => setPage(page - 1)}>
              Previous members
            </Button>
            <Button size="sm" variant="ghost" disabled={!members.data.hasNext} onClick={() => setPage(page + 1)}>
              More members
            </Button>
          </div>
        )}
      </div>
    </Dialog>
  )
}
