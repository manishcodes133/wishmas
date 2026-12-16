import { Navigate, useParams } from 'react-router'

/** Old `/organizer/events/:eventId/...` links: event management now lives in the event itself. */
export function LegacyOrganizerEventRedirect() {
  const { eventId = '' } = useParams()
  return <Navigate replace to={`/app/events/${eventId}/dashboard`} />
}
