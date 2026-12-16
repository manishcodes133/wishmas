import { Flag, MessageSquare, StickyNote } from 'lucide-react'
import { useState } from 'react'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { SelectField } from '@/components/forms/SelectField'
import { PageHeader } from '@/components/layout/PageHeader'
import { Pagination } from '@/components/navigation/Pagination'
import { Badge } from '@/components/ui/Badge'
import { Card } from '@/components/ui/Card'
import { cn } from '@/lib/cn'
import { useModerationQueue } from './hooks'
import { dateTime, humanize, moderationStatusLabels, moderationStatusTone, sourceLabels } from './labels'
import { ModerationCaseDialog } from './ModerationCaseDialog'
import type { ModerationSource, ModerationView, QueueItem } from './types'

const views: { value: ModerationView; label: string }[] = [
  { value: 'active', label: 'Needs attention' },
  { value: 'closed', label: 'Closed' },
  { value: 'all', label: 'All' },
]

/** Platform staff: reports from chat, the Christmas Wall and users. Metadata only until a case is opened. */
export function ModerationQueuePage() {
  const [view, setView] = useState<ModerationView>('active')
  const [source, setSource] = useState<ModerationSource | ''>('')
  const [page, setPage] = useState(0)
  const [open, setOpen] = useState<QueueItem | null>(null)
  const queue = useModerationQueue(view, source || undefined, page)

  return (
    <>
      <PageHeader title="Moderation" description="Reports across the platform. Private content stays hidden unless you record why you need it." />
      <div className="mb-4 flex flex-wrap items-end justify-between gap-3">
        <div role="group" aria-label="Queue" className="flex gap-2">
          {views.map((v) => (
            <button
              key={v.value}
              type="button"
              aria-pressed={view === v.value}
              onClick={() => (setView(v.value), setPage(0))}
              className={cn(
                'rounded-full border px-4 py-1.5 text-label transition-colors',
                view === v.value ? 'border-primary bg-primary-soft text-primary-ink' : 'border-border text-ink-muted hover:bg-surface-muted',
              )}
            >
              {v.label}
            </button>
          ))}
        </div>
        <SelectField
          label="Report type"
          hideLabel
          containerClassName="w-48"
          value={source}
          options={[{ value: '', label: 'All types' }, ...Object.entries(sourceLabels).map(([value, label]) => ({ value, label }))]}
          onChange={(e) => (setSource(e.target.value as ModerationSource | ''), setPage(0))}
        />
      </div>
      {queue.isPending ? (
        <SkeletonList rows={5} />
      ) : queue.isError ? (
        <ErrorState title="We couldn’t load the queue" error={queue.error} onRetry={() => void queue.refetch()} />
      ) : queue.data.items.length === 0 ? (
        <EmptyState icon={<Flag aria-hidden="true" />} title={view === 'active' ? 'Nothing needs attention' : 'No reports here'} description="New reports appear here as people send them." />
      ) : (
        <>
          <ul className="flex flex-col gap-3">
            {queue.data.items.map((item) => (
              <li key={`${item.source}:${item.reportId}`}>
                <Card padding="sm" className="transition-shadow hover:shadow-raised">
                  <button type="button" onClick={() => setOpen(item)} className="flex w-full flex-col gap-2 text-left focus-visible:outline-2 focus-visible:outline-focus">
                    <div className="flex flex-wrap items-center gap-2">
                      <Badge tone={moderationStatusTone[item.status]}>{moderationStatusLabels[item.status]}</Badge>
                      <Badge tone="neutral">{sourceLabels[item.source]}</Badge>
                      <span className="text-label text-ink">{humanize(item.reason)}</span>
                      <span className="ml-auto text-caption text-ink-muted">{dateTime.format(new Date(item.createdAt))}</span>
                    </div>
                    <p className="text-body-sm text-ink-muted">
                      {item.organization?.name ?? 'Unknown organization'}
                      {item.event && ` · ${item.event.name}`}
                      {item.subject && ` · about ${item.subject.name}`}
                      {item.reporter && ` · reported by ${item.reporter.name}`}
                    </p>
                    <div className="flex gap-4 text-caption text-ink-muted">
                      {item.details && (
                        <span className="inline-flex items-center gap-1">
                          <MessageSquare aria-hidden="true" className="size-3.5" /> Has details
                        </span>
                      )}
                      {item.notes > 0 && (
                        <span className="inline-flex items-center gap-1">
                          <StickyNote aria-hidden="true" className="size-3.5" /> {item.notes} {item.notes === 1 ? 'note' : 'notes'}
                        </span>
                      )}
                      {item.assignedTo && <span>Reviewing: {item.assignedTo.name}</span>}
                    </div>
                  </button>
                </Card>
              </li>
            ))}
          </ul>
          <Pagination className="mt-4" page={queue.data.page} totalPages={queue.data.totalPages} totalItems={queue.data.totalItems} pageSize={queue.data.size} onPageChange={setPage} />
        </>
      )}
      {open && <ModerationCaseDialog source={open.source} reportId={open.reportId} onClose={() => setOpen(null)} />}
    </>
  )
}
