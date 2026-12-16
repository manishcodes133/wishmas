import { Link2, Link2Off, RefreshCw } from 'lucide-react'
import { useState } from 'react'
import { useToast } from '@/components/feedback/useToast'
import { ConfirmDialog } from '@/components/overlay/ConfirmDialog'
import { Button } from '@/components/ui/Button'
import { Card, CardHeader } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import type { WishmasEvent } from '@/features/events/types'
import { CopyLink } from '@/features/invitations/CopyLink'
import { joinUrl } from './api'
import { useCreateJoinLink, useDisableJoinLink, useJoinLinkStatus } from './hooks'

/**
 * The event's shareable join link. It lets members of the organization register even when self sign-up
 * is off. Only its hash is stored, so the full link is shown once, right after it is created.
 */
export function JoinLinkPanel({ event }: { event: WishmasEvent }) {
  const toast = useToast()
  const usable = event.permissions.canEdit && ['UPCOMING', 'REGISTRATION_OPEN', 'REGISTRATION_CLOSED'].includes(event.status)
  const status = useJoinLinkStatus(event.id, event.permissions.isOrganizer)
  const create = useCreateJoinLink(event.id)
  const disable = useDisableJoinLink(event.id)
  const [link, setLink] = useState<string | null>(null)
  const [confirmDisable, setConfirmDisable] = useState(false)
  const enabled = status.data?.enabled ?? false

  const makeLink = () =>
    create.mutate(undefined, {
      onSuccess: ({ token }) => setLink(joinUrl(event.id, token)),
      onError: (e) => toast.error('The link couldn’t be created', describeAuthError(e)),
    })

  return (
    <Card>
      <CardHeader
        icon={<Link2 aria-hidden="true" />}
        title="Join link"
        description="Members of the organization who open it can register, even when self sign-up is off. Approval rules still apply."
      />
      {link ? (
        <div className="flex flex-col gap-2">
          <CopyLink link={link} label="Event join link" />
          <p className="text-helper text-ink-muted">Copy it now — for security it is shown only once. Creating a new link turns this one off.</p>
        </div>
      ) : (
        <p className="text-body-sm text-ink-muted">
          {enabled ? `A link is active (created ${new Date(status.data!.createdAt!).toLocaleDateString()}). Create a new one to see and share it.` : 'No link is active.'}
        </p>
      )}
      {usable && (
        <div className="mt-3 flex flex-wrap gap-2">
          <Button size="sm" variant="secondary" leftIcon={enabled ? <RefreshCw aria-hidden="true" /> : <Link2 aria-hidden="true" />} isLoading={create.isPending} onClick={makeLink}>
            {enabled ? 'Create a new link' : 'Create link'}
          </Button>
          {enabled && (
            <Button size="sm" variant="ghost" leftIcon={<Link2Off aria-hidden="true" />} onClick={() => setConfirmDisable(true)}>
              Turn off
            </Button>
          )}
        </div>
      )}
      <ConfirmDialog
        open={confirmDisable}
        onClose={() => !disable.isPending && setConfirmDisable(false)}
        isPending={disable.isPending}
        tone="danger"
        title="Turn off the join link?"
        description="Anyone who has the link can no longer use it to register. People already registered are not affected."
        confirmLabel="Turn off"
        onConfirm={() =>
          disable.mutate(undefined, {
            onSuccess: () => {
              setConfirmDisable(false)
              setLink(null)
              toast.success('Join link turned off')
            },
            onError: (e) => {
              setConfirmDisable(false)
              toast.error('That didn’t work', describeAuthError(e))
            },
          })
        }
      />
    </Card>
  )
}
