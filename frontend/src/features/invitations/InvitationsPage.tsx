import { Link2, MailPlus, MoreHorizontal, RefreshCw, Search, UserRoundX } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useParams } from 'react-router'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { SelectField } from '@/components/forms/SelectField'
import { TextField } from '@/components/forms/TextField'
import { PageHeader } from '@/components/layout/PageHeader'
import { Pagination } from '@/components/navigation/Pagination'
import { ConfirmDialog } from '@/components/overlay/ConfirmDialog'
import { Dialog } from '@/components/overlay/Dialog'
import { DropdownMenu, type DropdownItem } from '@/components/overlay/DropdownMenu'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { useOrganization } from '@/features/organizations/hooks'
import { roleLabels, roleTones } from '@/features/organizations/labels'
import { ApiClientError } from '@/services/apiClient'
import { CopyLink, LINK_WARNING } from './CopyLink'
import { useInvitations, useResendInvitation, useRevokeInvitation } from './hooks'
import { InviteDialog } from './InviteDialog'
import { deliveryLabels, invitationStatusLabels, invitationStatusTones, statusFilterOptions } from './labels'
import type { Invitation, InvitationStatusFilter } from './types'

const PAGE_SIZE = 20
const when = (iso: string) => new Date(iso).toLocaleDateString(undefined, { dateStyle: 'medium' })

/** Debounces a value so the list is not re-queried on every keystroke. */
function useDebounced<T>(value: T, delay = 300): T {
  const [debounced, setDebounced] = useState(value)
  useEffect(() => {
    const id = window.setTimeout(() => setDebounced(value), delay)
    return () => window.clearTimeout(id)
  }, [value, delay])
  return debounced
}

export function InvitationsPage() {
  const { organizationId = '' } = useParams()
  const { data: org } = useOrganization(organizationId)
  const toast = useToast()

  const [status, setStatus] = useState<InvitationStatusFilter>('ALL')
  const [searchText, setSearchText] = useState('')
  const search = useDebounced(searchText.trim())
  const [page, setPage] = useState(0)
  const [inviting, setInviting] = useState(false)
  const [revoking, setRevoking] = useState<Invitation | null>(null)
  const [linkFor, setLinkFor] = useState<{ email: string; link: string } | null>(null)

  const allowed = !!org?.permissions.canManageMembers
  const { data, isPending, isError, error, refetch, isPlaceholderData } = useInvitations(organizationId, { status, search, page, size: PAGE_SIZE }, allowed)
  const resend = useResendInvitation(organizationId)
  const revoke = useRevokeInvitation(organizationId)

  if (!org) return null

  if (!allowed) {
    return (
      <EmptyState
        title="Only owners and admins can manage invitations"
        description={org.status !== 'ACTIVE' ? `This organization is ${org.status.toLowerCase()}.` : 'Ask an owner or admin if you would like to invite someone.'}
      />
    )
  }

  const canInviteAdmins = org.currentUserRole === 'OWNER'
  const archived = org.status !== 'ACTIVE'

  const doResend = (invitation: Invitation, sendEmail: boolean) =>
    resend.mutate(
      { invitationId: invitation.id, sendEmail },
      {
        onSuccess: (result) => {
          if (result.inviteLink) setLinkFor({ email: invitation.invitedEmail, link: result.inviteLink })
          else toast.success('Invitation sent again', `A fresh link was emailed to ${invitation.invitedEmail}. The previous link no longer works.`)
        },
        onError: (e) => {
          const wait = e instanceof ApiClientError && e.code === 'RATE_LIMITED'
          toast.error(wait ? 'Please wait a moment' : 'That didn’t work', wait ? 'An invitation can be resent once a minute.' : describeAuthError(e))
        },
      },
    )

  const itemsFor = (invitation: Invitation): DropdownItem[] => [
    { label: 'Resend email', icon: <RefreshCw aria-hidden="true" />, onSelect: () => doResend(invitation, true), disabled: archived },
    { label: 'Get a new link to share', icon: <Link2 aria-hidden="true" />, onSelect: () => doResend(invitation, false), disabled: archived },
    { type: 'separator' },
    { label: 'Revoke invitation', icon: <UserRoundX aria-hidden="true" />, tone: 'danger', onSelect: () => setRevoking(invitation) },
  ]

  const confirmRevoke = () => {
    if (!revoking) return
    const target = revoking
    revoke.mutate(target.id, {
      onSuccess: () => {
        setRevoking(null)
        toast.success('Invitation revoked', `The link sent to ${target.invitedEmail} no longer works.`)
      },
      onError: (e) => {
        setRevoking(null)
        toast.error('That didn’t work', describeAuthError(e))
      },
    })
  }

  const filtered = status !== 'ALL' || search !== ''

  return (
    <>
      <PageHeader
        level="h2"
        title="Invitations"
        description="Invite people by email or with a private link. Each invitation works once, expires, and only the invited address can accept it."
        actions={
          <Button leftIcon={<MailPlus aria-hidden="true" />} onClick={() => setInviting(true)} disabled={archived}>
            Invite people
          </Button>
        }
      />

      <div className="mb-4 flex flex-col gap-3 sm:flex-row sm:items-end">
        <TextField
          label="Search by email"
          hideLabel
          placeholder="Search by email"
          type="search"
          leading={<Search aria-hidden="true" />}
          value={searchText}
          onChange={(event) => {
            setSearchText(event.target.value)
            setPage(0)
          }}
          containerClassName="sm:max-w-xs sm:flex-1"
        />
        <SelectField
          label="Status"
          hideLabel
          value={status}
          options={statusFilterOptions}
          onChange={(event) => {
            setStatus(event.target.value as InvitationStatusFilter)
            setPage(0)
          }}
          containerClassName="sm:w-48"
        />
      </div>

      {isPending && <SkeletonList rows={4} />}
      {isError && <ErrorState title="We couldn’t load the invitations" error={error} onRetry={() => void refetch()} />}
      {data && data.items.length === 0 && (
        <EmptyState
          title={filtered ? 'No invitations match' : 'No invitations yet'}
          description={filtered ? 'Try a different search or status.' : 'Invite the first person to start building this organization.'}
          action={!filtered && !archived ? <Button onClick={() => setInviting(true)}>Invite people</Button> : undefined}
        />
      )}

      {data && data.items.length > 0 && (
        <div aria-busy={isPlaceholderData || undefined} className={isPlaceholderData ? 'opacity-60 transition-opacity' : undefined}>
          <Card padding="none">
            <ul className="divide-y divide-border">
              {data.items.map((invitation) => (
                <li key={invitation.id} className="flex flex-wrap items-center gap-3 px-4 py-3 sm:px-5">
                  <div className="min-w-0 flex-1 basis-60">
                    <p className="truncate text-body font-medium text-ink">{invitation.invitedEmail}</p>
                    <p className="text-body-sm text-ink-muted">
                      Invited by {invitation.invitedBy} on {when(invitation.createdAt)}
                      {invitation.status === 'PENDING' && <> · expires {when(invitation.expiresAt)}</>}
                      {invitation.status === 'EXPIRED' && <> · expired {when(invitation.expiresAt)}</>}
                      {invitation.acceptedAt && <> · accepted {when(invitation.acceptedAt)}</>}
                      {invitation.declinedAt && <> · declined {when(invitation.declinedAt)}</>}
                      {invitation.revokedAt && <> · revoked {when(invitation.revokedAt)}</>}
                    </p>
                  </div>
                  <div className="flex flex-wrap items-center gap-2">
                    <Badge tone={roleTones[invitation.role]}>{roleLabels[invitation.role]}</Badge>
                    <Badge tone={invitationStatusTones[invitation.status]}>{invitationStatusLabels[invitation.status]}</Badge>
                    {invitation.status === 'PENDING' && invitation.deliveryStatus === 'FAILED' && <Badge tone="danger">{deliveryLabels.FAILED}</Badge>}
                    {invitation.status === 'PENDING' && invitation.deliveryStatus === 'NOT_SENT' && <Badge tone="neutral">{deliveryLabels.NOT_SENT}</Badge>}
                    {invitation.canManage && (
                      <DropdownMenu
                        items={itemsFor(invitation)}
                        trigger={(props) => (
                          <button
                            type="button"
                            aria-label={`Manage invitation for ${invitation.invitedEmail}`}
                            className="inline-flex size-9 items-center justify-center rounded-full text-ink-muted hover:bg-surface-muted hover:text-ink focus-visible:outline-2 focus-visible:outline-focus pointer-coarse:size-11"
                            {...props}
                          >
                            <MoreHorizontal className="size-5" aria-hidden="true" />
                          </button>
                        )}
                      />
                    )}
                  </div>
                </li>
              ))}
            </ul>
          </Card>
          <Pagination
            className="mt-4"
            label="Invitation pages"
            page={data.page}
            totalPages={data.totalPages}
            totalItems={data.totalItems}
            pageSize={data.size}
            onPageChange={setPage}
          />
        </div>
      )}

      <InviteDialog
        open={inviting}
        onClose={() => setInviting(false)}
        organizationId={organizationId}
        organizationName={org.name}
        canInviteAdmins={canInviteAdmins}
      />

      <ConfirmDialog
        open={!!revoking}
        onClose={() => !revoke.isPending && setRevoking(null)}
        onConfirm={confirmRevoke}
        isPending={revoke.isPending}
        tone="danger"
        title="Revoke this invitation?"
        description={`The link sent to ${revoking?.invitedEmail ?? ''} stops working immediately. You can invite them again later.`}
        confirmLabel="Revoke"
      />

      <Dialog
        open={!!linkFor}
        onClose={() => setLinkFor(null)}
        title="Your new invitation link"
        description={`For ${linkFor?.email ?? ''}. The previous link no longer works.`}
        footer={<Button onClick={() => setLinkFor(null)}>Done</Button>}
      >
        {linkFor && (
          <div className="flex flex-col gap-3">
            <CopyLink link={linkFor.link} label={`Invitation link for ${linkFor.email}`} />
            <p className="text-body-sm text-ink-muted">{LINK_WARNING} It is shown only now.</p>
          </div>
        )}
      </Dialog>
    </>
  )
}
