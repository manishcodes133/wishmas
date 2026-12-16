import { Clock, Globe2, Mail, Pencil, Phone, Settings } from 'lucide-react'
import { ErrorState } from '@/components/feedback/ErrorState'
import { Skeleton } from '@/components/feedback/Skeleton'
import { PageHeader } from '@/components/layout/PageHeader'
import { Avatar } from '@/components/ui/Avatar'
import { Badge } from '@/components/ui/Badge'
import { ButtonLink } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { useAuth } from '@/features/auth/authContext'
import { useMyProfile } from './hooks'
import { languageOptions } from './schemas'
import { useAvatarUrl } from './useAvatarUrl'

function Row({ icon, label, children }: { icon: React.ReactNode; label: string; children: React.ReactNode }) {
  return (
    <div className="flex gap-3 py-3">
      <span className="mt-0.5 text-secondary [&_svg]:size-5">{icon}</span>
      <div className="min-w-0">
        <dt className="text-helper text-ink-muted">{label}</dt>
        <dd className="mt-0.5 break-words text-body text-ink">{children}</dd>
      </div>
    </div>
  )
}

/** The signed-in user's profile at a glance. Editing happens on its own page. */
export function ProfileOverviewPage() {
  const { user } = useAuth()
  const avatarUrl = useAvatarUrl(user)
  const { data: profile, isPending, isError, error, refetch } = useMyProfile()

  const actions = (
    <>
      <ButtonLink to="/app/settings" variant="outline" leftIcon={<Settings className="size-4" aria-hidden="true" />}>
        Account settings
      </ButtonLink>
      <ButtonLink to="/app/profile/edit" leftIcon={<Pencil className="size-4" aria-hidden="true" />}>
        Edit profile
      </ButtonLink>
    </>
  )

  return (
    <>
      <PageHeader title="Profile" description="How you appear to the people you share an organization with." actions={actions} />

      {isPending && (
        <div aria-busy="true" className="flex flex-col gap-4">
          <Skeleton className="h-32 w-full" />
          <Skeleton className="h-64 w-full" />
        </div>
      )}
      {isError && <ErrorState title="We couldn’t load your profile" error={error} onRetry={() => void refetch()} />}

      {profile && (
        <div className="grid max-w-3xl gap-6">
          <Card className="flex flex-col items-start gap-5 sm:flex-row sm:items-center">
            <Avatar name={profile.effectiveName} src={avatarUrl} size="xl" className="[&>span]:size-24 [&>span]:text-title" />
            <div className="min-w-0">
              <h2 className="truncate text-heading text-ink">{profile.effectiveName}</h2>
              {profile.displayName && <p className="text-body-sm text-ink-muted">{profile.fullName}</p>}
              <div className="mt-2 flex flex-wrap items-center gap-2">
                {profile.username && <Badge tone="neutral">@{profile.username}</Badge>}
                <Badge tone={profile.emailVerified ? 'success' : 'warning'} dot>
                  {profile.emailVerified ? 'Email verified' : 'Email not verified'}
                </Badge>
              </div>
            </div>
          </Card>

          <Card>
            <h2 className="text-subheading text-ink">About</h2>
            {profile.bio ? (
              <p className="mt-2 whitespace-pre-line text-body text-ink">{profile.bio}</p>
            ) : (
              <p className="mt-2 text-body text-ink-muted">
                You haven’t written a bio yet. <a href="/app/profile/edit" className="text-primary underline-offset-2 hover:underline">Add one</a>.
              </p>
            )}
          </Card>

          <Card>
            <h2 className="text-subheading text-ink">Details</h2>
            <dl className="mt-2 divide-y divide-border">
              <Row icon={<Mail aria-hidden="true" />} label="Email (read-only)">
                {profile.email}
              </Row>
              {profile.phoneNumber && (
                <Row icon={<Phone aria-hidden="true" />} label="Phone">
                  {profile.phoneNumber}
                </Row>
              )}
              <Row icon={<Clock aria-hidden="true" />} label="Time zone">
                {profile.timeZone.replaceAll('_', ' ')}
              </Row>
              <Row icon={<Globe2 aria-hidden="true" />} label="Language">
                {languageOptions.find((l) => l.value === profile.preferredLanguage)?.label ?? profile.preferredLanguage}
              </Row>
            </dl>
            <p className="mt-3 text-body-sm text-ink-muted">
              Other members see only your name, username, bio and picture, never your email, phone, time zone or language.
            </p>
          </Card>
        </div>
      )}
    </>
  )
}
