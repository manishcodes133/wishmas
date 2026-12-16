import { Check, Link2, MoreHorizontal, Search, UserMinus, UserPlus, X } from 'lucide-react'
import { useEffect, useState } from 'react'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { ProgressBar } from '@/components/feedback/Progress'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { SelectField } from '@/components/forms/SelectField'
import { TextareaField } from '@/components/forms/TextareaField'
import { TextField } from '@/components/forms/TextField'
import { Pagination } from '@/components/navigation/Pagination'
import { Dialog } from '@/components/overlay/Dialog'
import { DropdownMenu, type DropdownItem } from '@/components/overlay/DropdownMenu'
import { Avatar } from '@/components/ui/Avatar'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { StatCard } from '@/components/ui/StatCard'
import { describeAuthError } from '@/features/auth/errors'
import { useCurrentEvent } from '@/features/events/useCurrentEvent'
import { WishlistStatusCard } from '@/features/wishlists/WishlistStatusCard'
import { AddParticipantDialog } from './AddParticipantDialog'
import { useDecideParticipant, useParticipants, useParticipantSummary } from './hooks'
import { JoinLinkPanel } from './JoinLinkPanel'
import { participantFilterOptions, participantStatusLabels, participantStatusTones, sourceLabels } from './labels'
import type { Participant } from './types'

const when = (iso: string) => new Date(iso).toLocaleDateString(undefined, { dateStyle: 'medium' })

function useDebounced<T>(value: T, delay = 300): T {
  const [debounced, setDebounced] = useState(value)
  useEffect(() => {
    const id = window.setTimeout(() => setDebounced(value), delay)
    return () => window.clearTimeout(id)
  }, [value, delay])
  return debounced
}

/** Organizers manage registrations here; confirmed participants see who else is taking part. */
export function ParticipantsPage() {
  const event = useCurrentEvent()
  const toast = useToast()
  const organizer = event.permissions.isOrganizer
  const manageable = organizer && event.permissions.canEdit && ['UPCOMING', 'REGISTRATION_OPEN', 'REGISTRATION_CLOSED'].includes(event.status)
  const [status, setStatus] = useState(organizer ? 'ALL' : 'APPROVED')
  const [searchText, setSearchText] = useState('')
  const search = useDebounced(searchText.trim())
  const [page, setPage] = useState(0)
  const [deciding, setDeciding] = useState<{ participant: Participant; action: 'reject' | 'remove' } | null>(null)
  const [reason, setReason] = useState('')
  const [adding, setAdding] = useState(false)

  const summary = useParticipantSummary(event.id)
  const { data, isPending, isError, error, refetch, isPlaceholderData } = useParticipants(event.id, { status, search, page, size: 20 })
  const decide = useDecideParticipant(event.id)

  const act = (participant: Participant, action: 'approve' | 'reject' | 'remove', why?: string) =>
    decide.mutate(
      { participantId: participant.id, action, reason: why },
      {
        onSuccess: () => {
          setDeciding(null)
          setReason('')
          toast.success(action === 'approve' ? `${participant.name} is taking part` : action === 'reject' ? 'Registration declined' : `${participant.name} was removed`)
        },
        onError: (e) => {
          setDeciding(null)
          toast.error('That didn’t work', describeAuthError(e))
        },
      },
    )

  const itemsFor = (p: Participant): DropdownItem[] => {
    const items: DropdownItem[] = []
    if (p.status === 'PENDING_APPROVAL') {
      items.push({ label: 'Approve', icon: <Check aria-hidden="true" />, onSelect: () => act(p, 'approve') })
      items.push({ label: 'Decline', icon: <X aria-hidden="true" />, tone: 'danger', onSelect: () => setDeciding({ participant: p, action: 'reject' }) })
    }
    if (p.status === 'APPROVED' || p.status === 'PENDING_APPROVAL') {
      items.push({ label: 'Remove from event', icon: <UserMinus aria-hidden="true" />, tone: 'danger', onSelect: () => setDeciding({ participant: p, action: 'remove' }) })
    }
    return items
  }

  const s = summary.data
  const capacity = s?.participantLimit ? Math.round(((s.approved + (s.pending ?? 0)) / s.participantLimit) * 100) : null

  return (
    <div className="flex flex-col gap-5">
      {s && (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <StatCard label="Taking part" value={String(s.approved)} description={s.minimumReached ? 'Minimum reached' : `${s.minimumParticipants} needed to run`} />
          <StatCard label="Places left" value={s.spotsLeft == null ? 'No limit' : String(s.spotsLeft)} description={s.participantLimit ? `of ${s.participantLimit}` : undefined} />
          {organizer && <StatCard label="Waiting for approval" value={String(s.pending ?? 0)} />}
          {organizer && <StatCard label="Onboarding not finished" value={String(s.onboardingIncomplete ?? 0)} description="Confirmed but not yet ready" />}
        </div>
      )}
      {capacity != null && <ProgressBar value={Math.min(capacity, 100)} label="Capacity used" showValue />}

      {organizer && <JoinLinkPanel event={event} />}
      {organizer && event.status !== 'DRAFT' && <WishlistStatusCard eventId={event.id} />}

      <div className="flex flex-col gap-3 sm:flex-row sm:items-end">
        <TextField
          label="Search participants"
          hideLabel
          type="search"
          placeholder="Search by name"
          leading={<Search aria-hidden="true" />}
          value={searchText}
          onChange={(e) => {
            setSearchText(e.target.value)
            setPage(0)
          }}
          containerClassName="sm:max-w-xs sm:flex-1"
        />
        {organizer && (
          <SelectField
            label="Status"
            hideLabel
            value={status}
            options={participantFilterOptions}
            onChange={(e) => {
              setStatus(e.target.value)
              setPage(0)
            }}
            containerClassName="sm:w-56"
          />
        )}
        {manageable && (
          <Button className="sm:ml-auto" leftIcon={<UserPlus aria-hidden="true" />} onClick={() => setAdding(true)}>
            Add member
          </Button>
        )}
      </div>

      {isPending && <SkeletonList rows={4} />}
      {isError && <ErrorState title="We couldn’t load the participants" error={error} onRetry={() => void refetch()} />}
      {data && data.items.length === 0 && (
        <EmptyState
          icon={<Link2 aria-hidden="true" />}
          title={search || status !== 'ALL' ? 'Nobody matches' : 'No registrations yet'}
          description={organizer ? 'Share the event with members of your organization, or add them yourself.' : undefined}
        />
      )}
      {data && data.items.length > 0 && (
        <div className={isPlaceholderData ? 'opacity-60 transition-opacity' : undefined} aria-busy={isPlaceholderData || undefined}>
          <Card padding="none">
            <ul className="divide-y divide-border">
              {data.items.map((p) => {
                const items = manageable ? itemsFor(p) : []
                return (
                  <li key={p.id} className="flex flex-wrap items-center gap-3 px-4 py-3 sm:px-5">
                    <Avatar name={p.name} size="sm" />
                    <div className="min-w-0 flex-1 basis-48">
                      <p className="truncate text-body font-medium text-ink">{p.name}</p>
                      <p className="text-body-sm text-ink-muted">
                        {sourceLabels[p.source]} · {when(p.registeredAt)}
                        {organizer && p.decisionReason && <> · “{p.decisionReason}”</>}
                      </p>
                    </div>
                    <div className="flex flex-wrap items-center gap-2">
                      {organizer && p.status === 'APPROVED' && !p.onboardingComplete && <Badge tone="gold">Not ready yet</Badge>}
                      <Badge tone={participantStatusTones[p.status]}>{participantStatusLabels[p.status]}</Badge>
                      {p.status === 'PENDING_APPROVAL' && manageable && (
                        <Button size="sm" variant="secondary" onClick={() => act(p, 'approve')} disabled={decide.isPending}>
                          Approve
                        </Button>
                      )}
                      {items.length > 0 && (
                        <DropdownMenu
                          items={items}
                          trigger={(props) => (
                            <button
                              type="button"
                              aria-label={`Manage ${p.name}`}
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
                )
              })}
            </ul>
          </Card>
          <Pagination className="mt-4" label="Participant pages" page={data.page} totalPages={data.totalPages} totalItems={data.totalItems} pageSize={data.size} onPageChange={setPage} />
        </div>
      )}

      <Dialog
        open={!!deciding}
        onClose={() => !decide.isPending && setDeciding(null)}
        title={deciding?.action === 'reject' ? `Decline ${deciding.participant.name}?` : `Remove ${deciding?.participant.name ?? ''}?`}
        description={
          deciding?.action === 'reject'
            ? 'They will see that their registration was declined, with your reason if you give one.'
            : 'Their place is released. Only an organizer can add them back.'
        }
        footer={
          <>
            <Button variant="ghost" onClick={() => setDeciding(null)} disabled={decide.isPending}>
              Keep
            </Button>
            <Button variant="danger" isLoading={decide.isPending} onClick={() => deciding && act(deciding.participant, deciding.action, reason.trim())}>
              {deciding?.action === 'reject' ? 'Decline' : 'Remove'}
            </Button>
          </>
        }
      >
        <TextareaField label="Reason" optional rows={3} maxLength={500} hint="Shown to the person." value={reason} onChange={(e) => setReason(e.target.value)} />
      </Dialog>

      {manageable && <AddParticipantDialog open={adding} onClose={() => setAdding(false)} event={event} />}
    </div>
  )
}
