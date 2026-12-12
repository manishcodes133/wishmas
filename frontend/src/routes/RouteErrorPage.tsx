import { isRouteErrorResponse, useRouteError } from 'react-router'
import { ErrorState } from '@/components/feedback/ErrorState'
import { ButtonLink } from '@/components/ui/Button'
import { NotFoundPage } from './NotFoundPage'

/** errorElement for the route tree: renders loader/render errors inside a route. */
export function RouteErrorPage() {
  const error = useRouteError()

  if (isRouteErrorResponse(error) && error.status === 404) {
    return <NotFoundPage />
  }

  return (
    <div className="container-page flex max-w-lg flex-col items-center gap-6 py-16">
      <ErrorState variant="page" title="This page hit a problem" error={error} onRetry={() => window.location.reload()} />
      <ButtonLink to="/" variant="ghost">
        Back to home
      </ButtonLink>
    </div>
  )
}
