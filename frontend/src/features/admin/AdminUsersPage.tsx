import { ShieldCheck, UserCheck, UserX, Users } from 'lucide-react'
import { useCallback, useState } from 'react'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { SelectField } from '@/components/forms/SelectField'
import { PageHeader } from '@/components/layout/PageHeader'
import { Pagination } from '@/components/navigation/Pagination'
import { Dialog } from '@/components/overlay/Dialog'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { Table, TableBody, TableCell, TableHead, TableHeaderCell, TableRow } from '@/components/ui/Table'
import { useAuth } from '@/features/auth/authContext'
import { describeAuthError } from '@/features/auth/errors'
import type { PlatformRole } from '@/features/auth/types'
import * as api from './api'
import { useAdminMutation, useAdminUsers } from './hooks'
import { accountStatusTone, dateOnly, roleLabels } from './labels'
import { ListToolbar } from './ListToolbar'
import { ReasonDialog } from './ReasonDialog'
import { RowActions } from './RowActions'
import type { AdminUser } from './types'

type Pending = { kind: 'suspend' | 'reinstate' | 'role'; user: AdminUser } | null

/** Platform admins: search accounts, suspend or reinstate them, and change platform roles. */
export function AdminUsersPage() {
  const { user: me } = useAuth()
  const toast = useToast()
  const [q, setQ] = useState('')
  const [role, setRole] = useState('')
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const [pending, setPending] = useState<Pending>(null)
  const [newRole, setNewRole] = useState<PlatformRole>('USER')
  const list = useAdminUsers({ q, role, status, page })
  const suspend = useAdminMutation((v: { id: string; reason: string }) => api.suspendUser(v.id, v.reason))
  const reinstate = useAdminMutation((v: { id: string; reason: string }) => api.reinstateUser(v.id, v.reason))
  const changeRole = useAdminMutation((v: { id: string; role: PlatformRole }) => api.changeRole(v.id, v.role))
  const onSearch = useCallback((text: string) => {
    setQ(text)
    setPage(0)
  }, [])

  const done = (title: string) => ({
    onSuccess: () => {
      toast.success(title)
      setPending(null)
    },
    onError: (e: unknown) => toast.error('That didn’t work', describeAuthError(e)),
  })

  return (
    <>
      <PageHeader title="Users" description="Accounts across the platform. Suspensions and role changes are recorded in the audit log." />
      <ListToolbar
        searchLabel="Search by name or e-mail"
        onSearch={onSearch}
        filters={[
          {
            label: 'Platform role',
            value: role,
            onChange: (v) => (setRole(v), setPage(0)),
            options: [{ value: '', label: 'All roles' }, ...Object.entries(roleLabels).map(([value, label]) => ({ value, label }))],
          },
          {
            label: 'Status',
            value: status,
            onChange: (v) => (setStatus(v), setPage(0)),
            options: [
              { value: '', label: 'All statuses' },
              { value: 'ACTIVE', label: 'Active' },
              { value: 'SUSPENDED', label: 'Suspended' },
              { value: 'DISABLED', label: 'Disabled' },
            ],
          },
        ]}
      />
      {list.isPending ? (
        <SkeletonList rows={6} />
      ) : list.isError ? (
        <ErrorState title="We couldn’t load users" error={list.error} onRetry={() => void list.refetch()} />
      ) : list.data.items.length === 0 ? (
        <EmptyState icon={<Users aria-hidden="true" />} title="No users found" description="Try another search or filter." />
      ) : (
        <>
          <Table caption="Users" hideCaption>
            <TableHead>
              <TableRow>
                <TableHeaderCell>User</TableHeaderCell>
                <TableHeaderCell>Platform role</TableHeaderCell>
                <TableHeaderCell>Status</TableHeaderCell>
                <TableHeaderCell>Organizations</TableHeaderCell>
                <TableHeaderCell>Joined</TableHeaderCell>
                <TableHeaderCell>
                  <span className="sr-only">Actions</span>
                </TableHeaderCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {list.data.items.map((u) => (
                <TableRow key={u.id}>
                  <TableCell>
                    <p className="font-medium text-ink">{u.name}</p>
                    <p className="text-caption text-ink-muted">
                      {u.email}
                      {!u.emailVerified && ' · not verified'}
                    </p>
                  </TableCell>
                  <TableCell>
                    <Badge tone={u.role === 'USER' ? 'neutral' : 'gold'}>{roleLabels[u.role]}</Badge>
                  </TableCell>
                  <TableCell>
                    <Badge tone={accountStatusTone[u.status] ?? 'neutral'}>{u.status.charAt(0) + u.status.slice(1).toLowerCase()}</Badge>
                    {u.suspensionReason && <p className="mt-1 max-w-56 truncate text-caption text-ink-muted" title={u.suspensionReason}>{u.suspensionReason}</p>}
                  </TableCell>
                  <TableCell>{u.organizations}</TableCell>
                  <TableCell>{dateOnly.format(new Date(u.createdAt))}</TableCell>
                  <TableCell className="text-right">
                    {u.id !== me?.id && (
                      <RowActions
                        label={`Actions for ${u.name}`}
                        items={[
                          u.status === 'SUSPENDED'
                            ? { label: 'Reinstate', icon: <UserCheck aria-hidden="true" />, onSelect: () => setPending({ kind: 'reinstate', user: u }) }
                            : {
                                label: 'Suspend',
                                icon: <UserX aria-hidden="true" />,
                                tone: 'danger' as const,
                                disabled: u.status !== 'ACTIVE' || u.role === 'PLATFORM_ADMIN',
                                onSelect: () => setPending({ kind: 'suspend', user: u }),
                              },
                          {
                            label: 'Change platform role',
                            icon: <ShieldCheck aria-hidden="true" />,
                            onSelect: () => {
                              setNewRole(u.role)
                              setPending({ kind: 'role', user: u })
                            },
                          },
                        ]}
                      />
                    )}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
          <Pagination className="mt-4" page={list.data.page} totalPages={list.data.totalPages} totalItems={list.data.totalItems} pageSize={list.data.size} onPageChange={setPage} />
        </>
      )}

      <ReasonDialog
        open={pending?.kind === 'suspend'}
        onClose={() => setPending(null)}
        title={`Suspend ${pending?.user.name ?? ''}?`}
        description="They are signed out everywhere at once and can’t sign in until reinstated. Their content and history are kept."
        confirmLabel="Suspend account"
        tone="danger"
        isPending={suspend.isPending}
        onSubmit={(reason) => pending && suspend.mutate({ id: pending.user.id, reason }, done('Account suspended'))}
      />
      <ReasonDialog
        open={pending?.kind === 'reinstate'}
        onClose={() => setPending(null)}
        title={`Reinstate ${pending?.user.name ?? ''}?`}
        description="They can sign in again straight away."
        confirmLabel="Reinstate"
        isPending={reinstate.isPending}
        onSubmit={(reason) => pending && reinstate.mutate({ id: pending.user.id, reason }, done('Account reinstated'))}
      />
      <Dialog
        open={pending?.kind === 'role'}
        onClose={() => setPending(null)}
        title={`Platform role for ${pending?.user.name ?? ''}`}
        description="Platform roles are separate from organization roles. The person is signed out so the new role applies at their next sign-in."
        footer={
          <>
            <Button variant="ghost" onClick={() => setPending(null)}>
              Cancel
            </Button>
            <Button
              disabled={!pending || newRole === pending.user.role}
              isLoading={changeRole.isPending}
              onClick={() => pending && changeRole.mutate({ id: pending.user.id, role: newRole }, done('Platform role changed'))}
            >
              Save role
            </Button>
          </>
        }
      >
        <SelectField
          label="Platform role"
          value={newRole}
          options={Object.entries(roleLabels).map(([value, label]) => ({ value, label }))}
          onChange={(e) => setNewRole(e.target.value as PlatformRole)}
          hint="Moderators review reports; admins also manage users, organizations, events and the audit log."
        />
      </Dialog>
    </>
  )
}
