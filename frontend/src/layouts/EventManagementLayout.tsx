import { NavLink, Outlet, useParams } from 'react-router'
import { PageHeader } from '@/components/layout/PageHeader'
import { cn } from '@/lib/cn'
import { eventManagementNav } from './navigation'

/**
 * Nested inside OrganizerLayout for `/organizer/events/:eventId/*`: event header plus a horizontally
 * scrollable sub-navigation. The event name will come from the events module.
 */
export function EventManagementLayout() {
  const { eventId = '' } = useParams()
  const base = `/organizer/events/${eventId}`

  return (
    <div>
      <PageHeader
        title="Event management"
        breadcrumbs={[{ label: 'Events', to: '/organizer/events' }, { label: 'Event' }]}
      />
      <nav aria-label="Event sections" className="-mx-4 mb-6 overflow-x-auto border-b border-border px-4 [scrollbar-width:none] sm:mx-0 sm:px-0">
        <ul className="flex gap-1">
          {eventManagementNav.map(({ label, to, icon: Icon, end }) => (
            <li key={label}>
              <NavLink
                to={to ? `${base}/${to}` : base}
                end={end}
                className={({ isActive }) =>
                  cn(
                    'relative flex min-h-11 items-center gap-2 whitespace-nowrap px-3 text-label transition-colors focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-focus',
                    isActive
                      ? 'text-primary after:absolute after:inset-x-2 after:-bottom-px after:h-0.5 after:rounded-full after:bg-primary'
                      : 'text-ink-muted hover:text-ink',
                  )
                }
              >
                <Icon className="size-4" aria-hidden="true" />
                {label}
              </NavLink>
            </li>
          ))}
        </ul>
      </nav>
      <Outlet />
    </div>
  )
}
