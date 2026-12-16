import { Plus } from 'lucide-react'
import { Link } from 'react-router'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonCard } from '@/components/feedback/Skeleton'
import { PageHeader } from '@/components/layout/PageHeader'
import { Badge } from '@/components/ui/Badge'
import { ButtonLink } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { Spotlight } from '@/components/motion/Spotlight'
import { useMyOrganizations } from './hooks'
import { membershipStatusLabels, membershipStatusTones, organizationStatusLabels, organizationStatusTones, roleLabels, roleTones, typeLabels, typeIcons } from './labels'
import { OrganizationLogo } from './OrganizationLogo'

/** "Which organizations and groups am I in?": the page people switch between them from. */
export function OrganizationsPage() {
  const { data, isPending, isError, error, refetch } = useMyOrganizations()

  return (
    <>
      <PageHeader
        title="Organizations"
        description="Your companies, groups and communities. You can belong to as many as you like."
        actions={
          <ButtonLink to="/app/organizations/create" leftIcon={<Plus className="size-4" aria-hidden="true" />}>
            Create organization
          </ButtonLink>
        }
      />

      {isPending && (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3" aria-busy="true">
          {[0, 1, 2].map((i) => (
            <SkeletonCard key={i} />
          ))}
        </div>
      )}

      {isError && <ErrorState title="We couldn’t load your organizations" error={error} onRetry={() => void refetch()} />}

      {data && data.length === 0 && (
        <EmptyState
          title="You’re not in an organization yet"
          description="Create one for your company, your friends or your family. You become its owner and can add people later."
          action={<ButtonLink to="/app/organizations/create">Create organization</ButtonLink>}
        />
      )}

      {data && data.length > 0 && (
        <ul className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {data.map((org) => {
            const TypeIcon = typeIcons[org.type]
            return (
              <li key={org.id}>
                <Spotlight className="h-full rounded-card">
                  <Card interactive className="flex h-full flex-col gap-4">
                    <div className="flex items-start gap-3">
                      <OrganizationLogo name={org.name} type={org.type} src={org.logoUrl} />
                      <div className="min-w-0 flex-1">
                        <h2 className="truncate font-sans text-subheading text-ink">
                          <Link to={`/app/organizations/${org.id}`} className="after:absolute after:inset-0 after:content-[''] focus-visible:outline-none">
                            {org.name}
                          </Link>
                        </h2>
                        <p className="mt-0.5 flex items-center gap-1.5 text-body-sm text-ink-muted">
                          <TypeIcon className="size-3.5" aria-hidden="true" />
                          {typeLabels[org.type]}
                        </p>
                      </div>
                    </div>
                    <div className="flex flex-wrap gap-2">
                      <Badge tone={roleTones[org.role]}>{roleLabels[org.role]}</Badge>
                      <Badge tone={membershipStatusTones[org.membershipStatus]} dot>
                        {membershipStatusLabels[org.membershipStatus]}
                      </Badge>
                      {org.status !== 'ACTIVE' && <Badge tone={organizationStatusTones[org.status]}>{organizationStatusLabels[org.status]}</Badge>}
                    </div>
                    <dl className="mt-auto flex items-center justify-between text-body-sm text-ink-muted">
                      <div>
                        <dt className="sr-only">Members</dt>
                        <dd>
                          {org.memberCount} {org.memberCount === 1 ? 'member' : 'members'}
                        </dd>
                      </div>
                      <div>
                        <dt className="sr-only">Created</dt>
                        <dd>Since {new Date(org.createdAt).toLocaleDateString(undefined, { month: 'short', year: 'numeric' })}</dd>
                      </div>
                    </dl>
                  </Card>
                </Spotlight>
              </li>
            )
          })}
        </ul>
      )}
    </>
  )
}
