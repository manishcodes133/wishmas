import { ScrollText } from 'lucide-react'
import { useState } from 'react'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { SelectField } from '@/components/forms/SelectField'
import { PageHeader } from '@/components/layout/PageHeader'
import { Pagination } from '@/components/navigation/Pagination'
import { Badge } from '@/components/ui/Badge'
import { Table, TableBody, TableCell, TableHead, TableHeaderCell, TableRow } from '@/components/ui/Table'
import { useAudit, useAuditActions } from './hooks'
import { dateTime, humanize } from './labels'
import type { AuditEntry } from './types'

const scopeTone = { PLATFORM: 'gold', ORGANIZATION: 'info', SYSTEM: 'neutral' } as const

/** Platform admins: the append-only audit log, newest first. */
export function AuditLogPage() {
  const [action, setAction] = useState('')
  const [scope, setScope] = useState('')
  const [page, setPage] = useState(0)
  const actions = useAuditActions()
  const log = useAudit({ action: action || undefined, scope: scope || undefined, page })

  return (
    <>
      <PageHeader title="Audit log" description="A permanent record of privileged and sensitive actions. Entries can’t be edited or deleted." />
      <div className="mb-4 grid gap-3 sm:grid-cols-2 lg:max-w-2xl">
        <SelectField
          label="Action"
          value={action}
          options={[{ value: '', label: 'All actions' }, ...(actions.data ?? []).map((a) => ({ value: a, label: humanize(a) }))]}
          onChange={(e) => (setAction(e.target.value), setPage(0))}
        />
        <SelectField
          label="Scope"
          value={scope}
          options={[
            { value: '', label: 'All scopes' },
            { value: 'PLATFORM', label: 'Platform staff' },
            { value: 'ORGANIZATION', label: 'Organizations' },
            { value: 'SYSTEM', label: 'System' },
          ]}
          onChange={(e) => (setScope(e.target.value), setPage(0))}
        />
      </div>
      {log.isPending ? (
        <SkeletonList rows={8} />
      ) : log.isError ? (
        <ErrorState title="We couldn’t load the audit log" error={log.error} onRetry={() => void log.refetch()} />
      ) : log.data.items.length === 0 ? (
        <EmptyState icon={<ScrollText aria-hidden="true" />} title="No entries" description="Nothing matches these filters yet." />
      ) : (
        <>
          <Table caption="Audit log" hideCaption>
            <TableHead>
              <TableRow>
                <TableHeaderCell>When</TableHeaderCell>
                <TableHeaderCell>Action</TableHeaderCell>
                <TableHeaderCell>By</TableHeaderCell>
                <TableHeaderCell>Organization</TableHeaderCell>
                <TableHeaderCell>Details</TableHeaderCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {log.data.items.map((e) => (
                <TableRow key={e.id}>
                  <TableCell className="whitespace-nowrap">{dateTime.format(new Date(e.occurredAt))}</TableCell>
                  <TableCell>
                    <p className="font-medium text-ink">{humanize(e.action)}</p>
                    <Badge tone={scopeTone[e.scope]}>{humanize(e.scope)}</Badge>
                  </TableCell>
                  <TableCell>{e.actorName ?? (e.actorUserId ? 'Deleted user' : 'System')}</TableCell>
                  <TableCell>{e.organizationName ?? '—'}</TableCell>
                  <TableCell>
                    <Details entry={e} />
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
          <Pagination className="mt-4" page={log.data.page} totalPages={log.data.totalPages} totalItems={log.data.totalItems} pageSize={log.data.size} onPageChange={setPage} />
        </>
      )}
    </>
  )
}

function Details({ entry }: { entry: AuditEntry }) {
  const pairs = Object.entries(entry.details)
  if (pairs.length === 0 && !entry.targetType) return <span className="text-ink-subtle">—</span>
  return (
    <dl className="flex flex-col gap-0.5 text-caption">
      {entry.targetType && (
        <div className="flex gap-1">
          <dt className="text-ink-muted">Target:</dt>
          <dd className="text-ink">{humanize(entry.targetType)}</dd>
        </div>
      )}
      {pairs.map(([k, v]) => (
        <div key={k} className="flex gap-1">
          <dt className="text-ink-muted">{humanize(k.replace(/([A-Z])/g, '_$1'))}:</dt>
          <dd className="max-w-72 break-words text-ink">{String(v)}</dd>
        </div>
      ))}
    </dl>
  )
}
