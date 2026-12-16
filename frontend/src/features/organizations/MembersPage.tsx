import { Flag, MoreHorizontal, ShieldCheck, ShieldOff, UserMinus, UserRoundCheck, UserRoundX } from 'lucide-react'
import { useState } from 'react'
import { useParams } from 'react-router'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { PageHeader } from '@/components/layout/PageHeader'
import { Pagination } from '@/components/navigation/Pagination'
import { ConfirmDialog } from '@/components/overlay/ConfirmDialog'
import { DropdownMenu, type DropdownItem } from '@/components/overlay/DropdownMenu'
import { Avatar } from '@/components/ui/Avatar'
import { Badge } from '@/components/ui/Badge'
import { Card } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { useUserAvatarUrl } from '@/features/profile/useUserAvatarUrl'
import { useChangeMemberRole, useChangeMemberStatus, useMembers, useOrganization, useRemoveMember } from './hooks'
import { membershipStatusLabels, membershipStatusTones, roleLabels, roleTones } from './labels'
import { ReportUserDialog } from './ReportUserDialog'
import type { Member, MembershipRole, Organization } from './types'

const PAGE_SIZE = 20

type PendingAction =
  | { kind: 'role'; member: Member; role: Exclude<MembershipRole, 'OWNER'> }
  | { kind: 'suspend' | 'reinstate' | 'remove'; member: Member }

/**
 * Mirrors the server's rules to decide which actions to offer: the owner manages admins and members,
 * an admin manages members only, nobody manages the owner or themselves. The server enforces them again.
 */
function canManage(org: Organization, member: Member): boolean {
  if (!org.permissions.canManageMembers || member.isCurrentUser || member.role === 'OWNER' || member.status === 'LEFT') return false
  return org.currentUserRole === 'OWNER' || member.role === 'MEMBER'
}

function MemberAvatar({ member }: { member: Member }) {
  const src = useUserAvatarUrl(member.userId, member.hasAvatar)
  return <Avatar name={member.displayName} src={src} size="md" />
}

export function MembersPage() {
  const { organizationId = '' } = useParams()
  const { data: org } = useOrganization(organizationId)
  const [page, setPage] = useState(0)
  const { data, isPending, isError, error, refetch } = useMembers(organizationId, page, PAGE_SIZE)
  const changeRole = useChangeMemberRole(organizationId)
  const changeStatus = useChangeMemberStatus(organizationId)
  const remove = useRemoveMember(organizationId)
  const toast = useToast()
  const [pending, setPending] = useState<PendingAction | null>(null)
  const [reporting, setReporting] = useState<Member | null>(null)
  if (!org) return null

  const busy = changeRole.isPending || changeStatus.isPending || remove.isPending
  const done = (message: string) => ({
    onSuccess: () => {
      setPending(null)
      toast.success(message)
    },
    onError: (e: unknown) => {
      setPending(null)
      toast.error('That didn’t work', describeAuthError(e))
    },
  })

  const confirm = () => {
    if (!pending) return
    const id = pending.member.membershipId
    switch (pending.kind) {
      case 'role':
        return changeRole.mutate({ membershipId: id, role: pending.role }, done(`${pending.member.displayName} is now ${roleLabels[pending.role].toLowerCase()}`))
      case 'suspend':
        return changeStatus.mutate({ membershipId: id, status: 'SUSPENDED' }, done(`${pending.member.displayName} was suspended`))
      case 'reinstate':
        return changeStatus.mutate({ membershipId: id, status: 'ACTIVE' }, done(`${pending.member.displayName} was reinstated`))
      case 'remove':
        return remove.mutate(id, done(`${pending.member.displayName} was removed`))
    }
  }

  const itemsFor = (member: Member): DropdownItem[] => {
    const report: DropdownItem = { label: 'Report to Wishmas', icon: <Flag aria-hidden="true" />, onSelect: () => setReporting(member) }
    if (!canManage(org, member)) return [report]
    const items: DropdownItem[] = []
    if (org.permissions.canChangeRoles && member.status === 'ACTIVE') {
      items.push(
        member.role === 'MEMBER'
          ? { label: 'Make admin', icon: <ShieldCheck aria-hidden="true" />, onSelect: () => setPending({ kind: 'role', member, role: 'ADMIN' }) }
          : { label: 'Make regular member', icon: <ShieldOff aria-hidden="true" />, onSelect: () => setPending({ kind: 'role', member, role: 'MEMBER' }) },
      )
    }
    items.push(
      member.status === 'SUSPENDED'
        ? { label: 'Reinstate', icon: <UserRoundCheck aria-hidden="true" />, onSelect: () => setPending({ kind: 'reinstate', member }) }
        : { label: 'Suspend', icon: <UserRoundX aria-hidden="true" />, onSelect: () => setPending({ kind: 'suspend', member }) },
      { type: 'separator' },
      { label: 'Remove from organization', icon: <UserMinus aria-hidden="true" />, tone: 'danger', onSelect: () => setPending({ kind: 'remove', member }) },
      { type: 'separator' },
      report,
    )
    return items
  }

  const dialog = (() => {
    if (!pending) return null
    const name = pending.member.displayName
    switch (pending.kind) {
      case 'role':
        return {
          title: pending.role === 'ADMIN' ? `Make ${name} an admin?` : `Make ${name} a regular member?`,
          description:
            pending.role === 'ADMIN'
              ? 'Admins can edit organization details and manage regular members.'
              : 'They will lose the ability to edit details and manage members.',
          label: pending.role === 'ADMIN' ? 'Make admin' : 'Make member',
          danger: false,
        }
      case 'suspend':
        return { title: `Suspend ${name}?`, description: 'They keep their place but lose access until you reinstate them.', label: 'Suspend', danger: true }
      case 'reinstate':
        return { title: `Reinstate ${name}?`, description: 'They will get their access back.', label: 'Reinstate', danger: false }
      case 'remove':
        return { title: `Remove ${name}?`, description: 'They lose access immediately and can only return if invited again.', label: 'Remove', danger: true }
    }
  })()

  return (
    <>
      <PageHeader level="h2" title="Members" description="People in this organization. Only names and roles are shown, never contact details." />

      {isPending && <SkeletonList rows={5} />}
      {isError && <ErrorState title="We couldn’t load the members" error={error} onRetry={() => void refetch()} />}
      {data && data.items.length === 0 && <EmptyState title="No members to show" />}

      {data && data.items.length > 0 && (
        <>
          <Card padding="none">
            <ul className="divide-y divide-border">
              {data.items.map((member) => (
                <li key={member.membershipId} className="flex flex-wrap items-center gap-3 px-4 py-3 sm:px-5">
                  <MemberAvatar member={member} />
                  <div className="min-w-0 flex-1">
                    <p className="truncate text-body font-medium text-ink">
                      {member.displayName}
                      {member.isCurrentUser && <span className="ml-2 text-body-sm font-normal text-ink-muted">(you)</span>}
                    </p>
                    <p className="text-body-sm text-ink-muted">Joined {new Date(member.joinedAt).toLocaleDateString(undefined, { dateStyle: 'medium' })}</p>
                  </div>
                  <div className="flex items-center gap-2">
                    <Badge tone={roleTones[member.role]}>{roleLabels[member.role]}</Badge>
                    {member.status !== 'ACTIVE' && <Badge tone={membershipStatusTones[member.status]}>{membershipStatusLabels[member.status]}</Badge>}
                    {!member.isCurrentUser && member.status !== 'LEFT' && (
                      <DropdownMenu
                        items={itemsFor(member)}
                        trigger={(props) => (
                          <button
                            type="button"
                            aria-label={`Actions for ${member.displayName}`}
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
            label="Members pages"
            page={data.page}
            totalPages={data.totalPages}
            totalItems={data.totalItems}
            pageSize={data.size}
            onPageChange={setPage}
          />
        </>
      )}

      <ReportUserDialog organizationId={organizationId} user={reporting} onClose={() => setReporting(null)} />

      {dialog && (
        <ConfirmDialog
          open
          onClose={() => !busy && setPending(null)}
          onConfirm={confirm}
          isPending={busy}
          tone={dialog.danger ? 'danger' : 'default'}
          title={dialog.title}
          description={dialog.description}
          confirmLabel={dialog.label}
        />
      )}
    </>
  )
}
