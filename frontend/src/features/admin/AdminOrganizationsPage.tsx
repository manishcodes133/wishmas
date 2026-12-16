import { Ban, Building2, CheckCircle2 } from 'lucide-react'
import { useCallback, useState } from 'react'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { PageHeader } from '@/components/layout/PageHeader'
import { Pagination } from '@/components/navigation/Pagination'
import { Badge } from '@/components/ui/Badge'
import { Table, TableBody, TableCell, TableHead, TableHeaderCell, TableRow } from '@/components/ui/Table'
import { describeAuthError } from '@/features/auth/errors'
import * as api from './api'
import { useAdminMutation, useAdminOrganizations } from './hooks'
import { accountStatusTone, dateOnly, humanize } from './labels'
import { ListToolbar } from './ListToolbar'
import { ReasonDialog } from './ReasonDialog'
import { RowActions } from './RowActions'
import type { AdminOrganization } from './types'

/** Platform admins: every organization, with suspension (read-only for everyone, the owner can’t lift it). */
export function AdminOrganizationsPage() {
  const toast = useToast()
  const [q, setQ] = useState('')
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const [pending, setPending] = useState<{ kind: 'suspend' | 'unsuspend'; org: AdminOrganization } | null>(null)
  const list = useAdminOrganizations({ q, status, page })
  const suspend = useAdminMutation((v: { id: string; reason: string }) => api.suspendOrganization(v.id, v.reason))
  const unsuspend = useAdminMutation((v: { id: string; reason: string }) => api.unsuspendOrganization(v.id, v.reason))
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
      <PageHeader title="Organizations" description="Every organization on the platform. Member lists and content stay with their organizers." />
      <ListToolbar
        searchLabel="Search organizations"
        onSearch={onSearch}
        filters={[
          {
            label: 'Status',
            value: status,
            onChange: (v) => (setStatus(v), setPage(0)),
            options: [
              { value: '', label: 'All statuses' },
              { value: 'ACTIVE', label: 'Active' },
              { value: 'ARCHIVED', label: 'Archived' },
              { value: 'SUSPENDED', label: 'Suspended' },
            ],
          },
        ]}
      />
      {list.isPending ? (
        <SkeletonList rows={6} />
      ) : list.isError ? (
        <ErrorState title="We couldn’t load organizations" error={list.error} onRetry={() => void list.refetch()} />
      ) : list.data.items.length === 0 ? (
        <EmptyState icon={<Building2 aria-hidden="true" />} title="No organizations found" description="Try another search or filter." />
      ) : (
        <>
          <Table caption="Organizations" hideCaption>
            <TableHead>
              <TableRow>
                <TableHeaderCell>Organization</TableHeaderCell>
                <TableHeaderCell>Owner</TableHeaderCell>
                <TableHeaderCell>Status</TableHeaderCell>
                <TableHeaderCell>Members</TableHeaderCell>
                <TableHeaderCell>Events</TableHeaderCell>
                <TableHeaderCell>Created</TableHeaderCell>
                <TableHeaderCell>
                  <span className="sr-only">Actions</span>
                </TableHeaderCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {list.data.items.map((o) => (
                <TableRow key={o.id}>
                  <TableCell>
                    <p className="font-medium text-ink">{o.name}</p>
                    <p className="text-caption text-ink-muted">{humanize(o.type)}</p>
                  </TableCell>
                  <TableCell>{o.ownerName ?? '—'}</TableCell>
                  <TableCell>
                    <Badge tone={accountStatusTone[o.status] ?? 'neutral'}>{humanize(o.status)}</Badge>
                    {o.suspensionReason && <p className="mt-1 max-w-56 truncate text-caption text-ink-muted" title={o.suspensionReason}>{o.suspensionReason}</p>}
                  </TableCell>
                  <TableCell>{o.members}</TableCell>
                  <TableCell>{o.events}</TableCell>
                  <TableCell>{dateOnly.format(new Date(o.createdAt))}</TableCell>
                  <TableCell className="text-right">
                    <RowActions
                      label={`Actions for ${o.name}`}
                      items={[
                        o.status === 'SUSPENDED'
                          ? { label: 'Lift suspension', icon: <CheckCircle2 aria-hidden="true" />, onSelect: () => setPending({ kind: 'unsuspend', org: o }) }
                          : { label: 'Suspend', icon: <Ban aria-hidden="true" />, tone: 'danger', onSelect: () => setPending({ kind: 'suspend', org: o }) },
                      ]}
                    />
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
        title={`Suspend ${pending?.org.name ?? ''}?`}
        description="The organization and all its events become read-only for everyone. Only platform admins can lift it."
        confirmLabel="Suspend organization"
        tone="danger"
        isPending={suspend.isPending}
        onSubmit={(reason) => pending && suspend.mutate({ id: pending.org.id, reason }, done('Organization suspended'))}
      />
      <ReasonDialog
        open={pending?.kind === 'unsuspend'}
        onClose={() => setPending(null)}
        title={`Lift the suspension of ${pending?.org.name ?? ''}?`}
        description="The organization becomes active again."
        confirmLabel="Lift suspension"
        isPending={unsuspend.isPending}
        onSubmit={(reason) => pending && unsuspend.mutate({ id: pending.org.id, reason }, done('Suspension lifted'))}
      />
    </>
  )
}
