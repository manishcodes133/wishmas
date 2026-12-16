import { CalendarDays, XCircle } from 'lucide-react'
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
import { statusLabels, statusTones } from '@/features/events/labels'
import type { EventStatus } from '@/features/events/types'
import * as api from './api'
import { useAdminEvents, useAdminMutation } from './hooks'
import { dateOnly, humanize } from './labels'
import { ListToolbar } from './ListToolbar'
import { ReasonDialog } from './ReasonDialog'
import { RowActions } from './RowActions'
import type { AdminEvent } from './types'

const FINAL = ['COMPLETED', 'CANCELLED']

/** Platform admins: events across all organizations. No participants, wishlists or assignments here. */
export function AdminEventsPage() {
  const toast = useToast()
  const [q, setQ] = useState('')
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const [cancelling, setCancelling] = useState<AdminEvent | null>(null)
  const list = useAdminEvents({ q, status, page })
  const cancel = useAdminMutation((v: { id: string; reason: string }) => api.cancelEvent(v.id, v.reason))
  const onSearch = useCallback((text: string) => {
    setQ(text)
    setPage(0)
  }, [])

  return (
    <>
      <PageHeader title="Events" description="Every event on the platform, with aggregate participation only." />
      <ListToolbar
        searchLabel="Search events or organizations"
        onSearch={onSearch}
        filters={[
          {
            label: 'Status',
            value: status,
            onChange: (v) => (setStatus(v), setPage(0)),
            options: [{ value: '', label: 'All statuses' }, ...Object.entries(statusLabels).map(([value, label]) => ({ value, label }))],
          },
        ]}
      />
      {list.isPending ? (
        <SkeletonList rows={6} />
      ) : list.isError ? (
        <ErrorState title="We couldn’t load events" error={list.error} onRetry={() => void list.refetch()} />
      ) : list.data.items.length === 0 ? (
        <EmptyState icon={<CalendarDays aria-hidden="true" />} title="No events found" description="Try another search or filter." />
      ) : (
        <>
          <Table caption="Events" hideCaption>
            <TableHead>
              <TableRow>
                <TableHeaderCell>Event</TableHeaderCell>
                <TableHeaderCell>Organization</TableHeaderCell>
                <TableHeaderCell>Status</TableHeaderCell>
                <TableHeaderCell>Participants</TableHeaderCell>
                <TableHeaderCell>Created</TableHeaderCell>
                <TableHeaderCell>
                  <span className="sr-only">Actions</span>
                </TableHeaderCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {list.data.items.map((e) => (
                <TableRow key={e.id}>
                  <TableCell>
                    <p className="font-medium text-ink">{e.name}</p>
                    <p className="text-caption text-ink-muted">{humanize(e.type)}</p>
                  </TableCell>
                  <TableCell>{e.organizationName}</TableCell>
                  <TableCell>
                    <Badge tone={statusTones[e.status as EventStatus] ?? 'neutral'}>{statusLabels[e.status as EventStatus] ?? humanize(e.status)}</Badge>
                  </TableCell>
                  <TableCell>{e.participants}</TableCell>
                  <TableCell>{dateOnly.format(new Date(e.createdAt))}</TableCell>
                  <TableCell className="text-right">
                    {!FINAL.includes(e.status) && (
                      <RowActions
                        label={`Actions for ${e.name}`}
                        items={[{ label: 'Cancel event', icon: <XCircle aria-hidden="true" />, tone: 'danger', onSelect: () => setCancelling(e) }]}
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
        open={!!cancelling}
        onClose={() => setCancelling(null)}
        title={`Cancel ${cancelling?.name ?? ''}?`}
        description="Participants are notified with the reason. The event, its history and matching records are kept. This can’t be undone."
        confirmLabel="Cancel event"
        tone="danger"
        isPending={cancel.isPending}
        onSubmit={(reason) =>
          cancelling &&
          cancel.mutate(
            { id: cancelling.id, reason },
            {
              onSuccess: () => {
                toast.success('Event cancelled')
                setCancelling(null)
              },
              onError: (err) => toast.error('Couldn’t cancel the event', describeAuthError(err)),
            },
          )
        }
      />
    </>
  )
}
