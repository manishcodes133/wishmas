import { Globe, Lock } from 'lucide-react'
import { NavLink, Outlet, useParams } from 'react-router'
import { Alert } from '@/components/feedback/Alert'
import { ErrorState } from '@/components/feedback/ErrorState'
import { Skeleton } from '@/components/feedback/Skeleton'
import { Badge } from '@/components/ui/Badge'
import { ButtonLink } from '@/components/ui/Button'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'
import { cn } from '@/lib/cn'
import { ApiClientError } from '@/services/apiClient'
import { useOrganization } from './hooks'
import { membershipStatusLabels, organizationStatusLabels, organizationStatusTones, roleLabels, roleTones, typeLabels, visibilityLabels } from './labels'
import { OrganizationLogo } from './OrganizationLogo'

const tab =
  'inline-flex h-11 items-center border-b-2 px-1 text-label transition-colors focus-visible:outline-2 focus-visible:outline-focus'

/** Shared header and sub-navigation for one organization. Pages render inside via <Outlet />. */
export function OrganizationFrame() {
  const { organizationId } = useParams()
  const { data: org, isPending, isError, error, refetch } = useOrganization(organizationId)
  useDocumentTitle(org?.name ?? 'Organization')

  if (isPending) {
    return (
      <div aria-busy="true" className="flex flex-col gap-4">
        <Skeleton className="h-20 w-full max-w-xl" />
        <Skeleton className="h-10 w-72" />
        <Skeleton className="h-48 w-full" />
      </div>
    )
  }

  if (isError) {
    const status = error instanceof ApiClientError ? error.status : 0
    if (status === 404) {
      return (
        <EmptyState
          title="Organization not found"
          description="It may not exist, or you may not have access to it. Private organizations are only visible to their members."
          action={<ButtonLink to="/app/organizations">Back to your organizations</ButtonLink>}
        />
      )
    }
    if (status === 403) {
      return (
        <EmptyState
          title="You don’t have access right now"
          description="Your membership of this organization is suspended. Ask an owner or admin to reinstate it."
          action={<ButtonLink to="/app/organizations">Back to your organizations</ButtonLink>}
        />
      )
    }
    return <ErrorState title="We couldn’t load this organization" error={error} onRetry={() => void refetch()} />
  }

  const base = `/app/organizations/${org.id}`
  const links = [
    { to: base, label: 'Overview', end: true, show: true },
    { to: `${base}/events`, label: 'Events', end: false, show: true },
    { to: `${base}/members`, label: 'Members', end: false, show: org.permissions.canViewMembers },
    { to: `${base}/invitations`, label: 'Invitations', end: false, show: org.permissions.canManageMembers },
    { to: `${base}/analytics`, label: 'Analytics', end: false, show: org.permissions.canManageMembers },
    { to: `${base}/settings`, label: 'Settings', end: false, show: org.permissions.canUpdateDetails || org.permissions.canArchive },
  ].filter((link) => link.show)

  return (
    <>
      <header className="flex flex-col gap-4 sm:flex-row sm:items-center">
        <OrganizationLogo name={org.name} type={org.type} src={org.logoUrl} size="lg" />
        <div className="min-w-0">
          <h1 className="truncate text-title text-ink">{org.name}</h1>
          <div className="mt-2 flex flex-wrap items-center gap-2">
            <Badge>{typeLabels[org.type]}</Badge>
            <Badge tone="neutral">
              {org.visibility === 'PRIVATE' ? <Lock className="size-3" aria-hidden="true" /> : <Globe className="size-3" aria-hidden="true" />}
              {visibilityLabels[org.visibility]}
            </Badge>
            {org.currentUserRole && <Badge tone={roleTones[org.currentUserRole]}>{roleLabels[org.currentUserRole]}</Badge>}
            {org.status !== 'ACTIVE' && <Badge tone={organizationStatusTones[org.status]}>{organizationStatusLabels[org.status]}</Badge>}
            {org.currentUserMembershipStatus && org.currentUserMembershipStatus !== 'ACTIVE' && (
              <Badge tone="warning">{membershipStatusLabels[org.currentUserMembershipStatus]}</Badge>
            )}
          </div>
        </div>
      </header>

      {org.status !== 'ACTIVE' && (
        <Alert tone="warning" className="mt-6" title={`This organization is ${organizationStatusLabels[org.status].toLowerCase()}`}>
          {org.status === 'ARCHIVED'
            ? 'It is read-only. The owner can restore it from Settings.'
            : 'It is read-only while Wishmas support reviews it.'}
        </Alert>
      )}

      {links.length > 1 && (
        <nav aria-label={`${org.name} sections`} className="mt-6 flex gap-6 overflow-x-auto border-b border-border">
          {links.map((link) => (
            <NavLink
              key={link.to}
              to={link.to}
              end={link.end}
              className={({ isActive }) =>
                cn(tab, isActive ? 'border-primary text-primary' : 'border-transparent text-ink-muted hover:text-ink')
              }
            >
              {link.label}
            </NavLink>
          ))}
        </nav>
      )}

      <div className="mt-6 sm:mt-8">
        <Outlet />
      </div>
    </>
  )
}
