import { Navigate, Outlet, useLocation } from 'react-router'
import { LoadingState } from '@/components/feedback/LoadingState'
import { ForbiddenPage } from '@/routes/ForbiddenPage'
import { useAuth } from './authContext'
import { stashFragment } from './pendingFragment'
import type { PlatformRole } from './types'

/**
 * Route guard. Renders the nested routes only for a signed-in user (and, optionally, a given
 * platform role). Guests are sent to the login page with a return path; an expired session lands
 * there with an explanation.
 *
 * This is a usability layer. The backend independently rejects every unauthenticated or
 * unauthorized request, so bypassing the guard in the browser exposes nothing.
 */
export function RequireAuth({ roles }: { roles?: PlatformRole[] }) {
  const { status, user, signedOutReason } = useAuth()
  const location = useLocation()

  if (status === 'loading') {
    return (
      <div className="container-page flex min-h-dvh items-center justify-center">
        <LoadingState label="Loading your account…" />
      </div>
    )
  }

  if (status === 'unauthenticated' || !user) {
    // A join link carries its token in the fragment, which must not travel in `next`; keep it for this tab.
    stashFragment(location.pathname, location.hash)
    const params = new URLSearchParams({ next: location.pathname + location.search })
    if (signedOutReason === 'expired') params.set('reason', 'expired')
    return <Navigate to={`/login?${params.toString()}`} replace />
  }

  if (roles && !roles.includes(user.role)) {
    return <ForbiddenPage />
  }

  return <Outlet />
}
