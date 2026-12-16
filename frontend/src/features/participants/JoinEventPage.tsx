import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { takeStashedFragment } from '@/features/auth/pendingFragment'
import { useCurrentEvent } from '@/features/events/useCurrentEvent'
import { ParticipationPanel } from './ParticipationPanel'

/**
 * Reads the token from the URL fragment once, then removes it from the address bar and history. After
 * a sign-in detour the fragment comes back from this tab's session storage instead.
 */
function useFragmentToken(): string | undefined {
  const [token] = useState(() => {
    const fragment = window.location.hash || takeStashedFragment(window.location.pathname) || ''
    const match = /(?:^|&)t=([^&]+)/.exec(fragment.replace(/^#/, ''))
    if (match) window.history.replaceState(window.history.state, '', window.location.pathname + window.location.search)
    return match ? decodeURIComponent(match[1]!) : undefined
  })
  return token
}

/** Landing page of a shareable join link: `/app/events/:eventId/join#t=<token>`. */
export function JoinEventPage() {
  const event = useCurrentEvent()
  const token = useFragmentToken()
  return (
    <div className="flex flex-col gap-4">
      {!token && (
        <Alert tone="info" title="No join link found">
          This page works with the link an organizer shared. You can still join from the event page if sign-up is open.
        </Alert>
      )}
      <ParticipationPanel event={event} linkToken={token} />
    </div>
  )
}
