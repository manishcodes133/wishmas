import { CalendarDays, CalendarPlus, Gift, Search, Users } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { SelectField } from '@/components/forms/SelectField'
import { TextField } from '@/components/forms/TextField'
import { PageHeader } from '@/components/layout/PageHeader'
import { Pagination } from '@/components/navigation/Pagination'
import { Badge } from '@/components/ui/Badge'
import { ButtonLink } from '@/components/ui/Button'
import { useOrganization } from '@/features/organizations/hooks'
import { useEvents } from './hooks'
import { EventCover } from './EventCover'
import { formatInZone, sortOptions, statusFilterOptions, statusLabels, statusTones, typeFilterOptions, typeLabels } from './labels'
import type { EventSort, EventStatusFilter, EventSummary, EventTypeFilter } from './types'

const PAGE_SIZE = 12

function useDebounced<T>(value: T, delay = 300): T {
  const [debounced, setDebounced] = useState(value)
  useEffect(() => {
    const id = window.setTimeout(() => setDebounced(value), delay)
    return () => window.clearTimeout(id)
  }, [value, delay])
  return debounced
}

/** The organization's events. Members see published events; organizers also see drafts. */
export function OrganizationEventsPage() {
  const { organizationId = '' } = useParams()
  const { data: org } = useOrganization(organizationId)
  const [status, setStatus] = useState<EventStatusFilter>('ALL')
  const [type, setType] = useState<EventTypeFilter>('ALL')
  const [sortValue, setSortValue] = useState('created:desc')
  const [searchText, setSearchText] = useState('')
  const search = useDebounced(searchText.trim())
  const [page, setPage] = useState(0)
  const [sort, order] = sortValue.split(':') as [EventSort, 'asc' | 'desc']

  const { data, isPending, isError, error, refetch, isPlaceholderData } = useEvents(organizationId, { status, type, search, sort, order, page, size: PAGE_SIZE })

  if (!org) return null
  const canCreate = org.permissions.canUpdateDetails && org.status === 'ACTIVE'
  const createAction = canCreate ? (
    <ButtonLink to={`/app/organizations/${organizationId}/events/create`} leftIcon={<CalendarPlus aria-hidden="true" />}>
      Create event
    </ButtonLink>
  ) : undefined
  const filtered = status !== 'ALL' || type !== 'ALL' || search !== ''
  const reset = () => setPage(0)

  return (
    <>
      <PageHeader
        level="h2"
        title="Events"
        description={org.permissions.canUpdateDetails ? 'Drafts are visible only to owners and admins until you publish them.' : 'Christmas events in this organization.'}
        actions={createAction}
      />

      <div className="mb-5 grid gap-3 sm:grid-cols-2 lg:grid-cols-[1fr_12rem_12rem_14rem]">
        <TextField
          label="Search events"
          hideLabel
          type="search"
          placeholder="Search by name"
          leading={<Search aria-hidden="true" />}
          value={searchText}
          onChange={(event) => {
            setSearchText(event.target.value)
            reset()
          }}
        />
        <SelectField
          label="Status"
          hideLabel
          value={status}
          options={org.permissions.canUpdateDetails ? statusFilterOptions : statusFilterOptions.filter((o) => o.value !== 'DRAFT')}
          onChange={(event) => {
            setStatus(event.target.value as EventStatusFilter)
            reset()
          }}
        />
        <SelectField
          label="Type"
          hideLabel
          value={type}
          options={typeFilterOptions}
          onChange={(event) => {
            setType(event.target.value as EventTypeFilter)
            reset()
          }}
        />
        <SelectField
          label="Sort"
          hideLabel
          value={sortValue}
          options={sortOptions}
          onChange={(event) => {
            setSortValue(event.target.value)
            reset()
          }}
        />
      </div>

      {isPending && <SkeletonList rows={4} />}
      {isError && <ErrorState title="We couldn’t load the events" error={error} onRetry={() => void refetch()} />}
      {data && data.items.length === 0 && (
        <EmptyState
          icon={<Gift aria-hidden="true" />}
          title={filtered ? 'No events match' : 'No events yet'}
          description={
            filtered
              ? 'Try a different search or filter.'
              : canCreate
                ? 'Create the first Christmas event for this organization — a Secret Santa, a gift swap or a party.'
                : 'When organizers publish an event, it will appear here.'
          }
          action={!filtered ? createAction : undefined}
        />
      )}

      {data && data.items.length > 0 && (
        <div aria-busy={isPlaceholderData || undefined} className={isPlaceholderData ? 'opacity-60 transition-opacity' : undefined}>
          <ul className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {data.items.map((event) => (
              <li key={event.id}>
                <EventCard event={event} />
              </li>
            ))}
          </ul>
          <Pagination
            className="mt-5"
            label="Event pages"
            page={data.page}
            totalPages={data.totalPages}
            totalItems={data.totalItems}
            pageSize={data.size}
            onPageChange={setPage}
          />
        </div>
      )}
    </>
  )
}

function EventCard({ event }: { event: EventSummary }) {
  return (
    <Link
      to={`/app/events/${event.id}`}
      className="group flex h-full flex-col overflow-hidden rounded-card border border-border bg-surface transition-shadow hover:shadow-raised focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-focus"
    >
      <EventCover src={event.coverImageUrl} type={event.eventType} className="h-28" />
      <div className="flex flex-1 flex-col gap-3 p-4">
        <div className="flex flex-wrap items-center gap-2">
          <Badge tone={statusTones[event.status]} size="sm">
            {statusLabels[event.status]}
          </Badge>
          <Badge size="sm">{typeLabels[event.eventType]}</Badge>
        </div>
        <h3 className="line-clamp-2 text-subheading text-ink group-hover:text-primary">{event.name}</h3>
        <dl className="mt-auto flex flex-col gap-1 text-body-sm text-ink-muted">
          <div className="flex items-center gap-2">
            <CalendarDays className="size-4 shrink-0" aria-hidden="true" />
            <dt className="sr-only">Gift exchange</dt>
            <dd>{event.giftExchangeAt ? `Exchange ${formatInZone(event.giftExchangeAt, event.timeZone)}` : 'Exchange date not set'}</dd>
          </div>
          <div className="flex items-center gap-2">
            <Users className="size-4 shrink-0" aria-hidden="true" />
            <dt className="sr-only">Participants</dt>
            <dd>
              {`${event.participantCount ?? 0}${event.participantLimit ? ` of ${event.participantLimit}` : ''} taking part`}
            </dd>
          </div>
        </dl>
      </div>
    </Link>
  )
}
