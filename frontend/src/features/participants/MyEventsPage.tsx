import { Gift } from 'lucide-react'
import { useState } from 'react'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { SelectField } from '@/components/forms/SelectField'
import { PageHeader } from '@/components/layout/PageHeader'
import { Pagination } from '@/components/navigation/Pagination'
import { ButtonLink } from '@/components/ui/Button'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'
import { useMyEvents } from './hooks'
import { MyEventCard } from './MyEventCard'

/** Every event the signed-in user takes part in (or has asked to join), across their organizations. */
export function MyEventsPage() {
  useDocumentTitle('My events')
  const [scope, setScope] = useState<'active' | 'all'>('active')
  const [page, setPage] = useState(0)
  const { data, isPending, isError, error, refetch } = useMyEvents(scope, page)

  return (
    <>
      <PageHeader title="My events" description="Events you are taking part in or waiting to join." />
      <SelectField
        label="Show"
        hideLabel
        value={scope}
        options={[
          { value: 'active', label: 'Current registrations' },
          { value: 'all', label: 'Everything, including past and declined' },
        ]}
        onChange={(e) => {
          setScope(e.target.value as 'active' | 'all')
          setPage(0)
        }}
        containerClassName="mb-5 sm:w-80"
      />
      {isPending && <SkeletonList rows={3} />}
      {isError && <ErrorState title="We couldn’t load your events" error={error} onRetry={() => void refetch()} />}
      {data && data.items.length === 0 && (
        <EmptyState
          icon={<Gift aria-hidden="true" />}
          title="You haven’t joined any events yet"
          description="Open one of your organizations to see its events and join one."
          action={<ButtonLink to="/app/organizations">Your organizations</ButtonLink>}
        />
      )}
      {data && data.items.length > 0 && (
        <>
          <ul className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {data.items.map((e) => (
              <li key={e.eventId}>
                <MyEventCard event={e} />
              </li>
            ))}
          </ul>
          <Pagination className="mt-5" label="My event pages" page={data.page} totalPages={data.totalPages} totalItems={data.totalItems} pageSize={data.size} onPageChange={setPage} />
        </>
      )}
    </>
  )
}
