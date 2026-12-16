import { CalendarClock, MailWarning, ShieldAlert } from 'lucide-react'
import { useEffect, useState, type ReactNode } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { Alert } from '@/components/feedback/Alert'
import { ErrorState } from '@/components/feedback/ErrorState'
import { LoadingState } from '@/components/feedback/LoadingState'
import { useToast } from '@/components/feedback/useToast'
import { ConfirmDialog } from '@/components/overlay/ConfirmDialog'
import { Badge } from '@/components/ui/Badge'
import { Button, ButtonLink } from '@/components/ui/Button'
import { useAuth } from '@/features/auth/authContext'
import { AuthPageFrame } from '@/features/auth/AuthPageFrame'
import { describeAuthError } from '@/features/auth/errors'
import { ResendVerificationForm } from '@/features/auth/ResendVerification'
import { roleLabels } from '@/features/organizations/labels'
import { OrganizationLogo } from '@/features/organizations/OrganizationLogo'
import { ApiClientError } from '@/services/apiClient'
import { maskEmail } from './emails'
import { useAcceptInvitation, useDeclineInvitation, useInvitationPreview } from './hooks'
import type { InvitationPreview } from './types'

/**
 * The invitation link carries a secret, so while this page is open the browser sends no referrer
 * and search engines are told to ignore it. (There is no analytics on this app; keep it that way
 * for token-bearing URLs.)
 */
function useProtectLinkPage() {
  useEffect(() => {
    const tags = [
      Object.assign(document.createElement('meta'), { name: 'referrer', content: 'no-referrer' }),
      Object.assign(document.createElement('meta'), { name: 'robots', content: 'noindex, nofollow' }),
    ]
    tags.forEach((tag) => document.head.appendChild(tag))
    return () => tags.forEach((tag) => tag.remove())
  }, [])
}

const longDate = (iso: string) => new Date(iso).toLocaleString(undefined, { dateStyle: 'long', timeStyle: 'short' })

/** A terminal state: the invitation can no longer be used. */
function Unusable({ title, children, action }: { title: string; children: ReactNode; action?: ReactNode }) {
  return (
    <AuthPageFrame title={title}>
      <div className="flex flex-col gap-5">
        <p className="text-body text-ink-muted">{children}</p>
        {action}
      </div>
    </AuthPageFrame>
  )
}

export function InvitationPage() {
  const { token = '' } = useParams()
  useProtectLinkPage()
  const navigate = useNavigate()
  const toast = useToast()
  const { status: authStatus, user, signOut } = useAuth()
  const preview = useInvitationPreview(token)
  const accept = useAcceptInvitation(token)
  const decline = useDeclineInvitation(token)
  const [confirmDecline, setConfirmDecline] = useState(false)
  const [declined, setDeclined] = useState(false)

  const here = `/invitations/${token}`
  const next = encodeURIComponent(here)

  if (preview.isPending || authStatus === 'loading') {
    return (
      <AuthPageFrame title="Your invitation">
        <LoadingState label="Opening your invitation…" />
      </AuthPageFrame>
    )
  }

  if (preview.isError) {
    const status = preview.error instanceof ApiClientError ? preview.error.status : 0
    if (status === 404) {
      return (
        <Unusable
          title="This invitation link isn’t valid"
          action={
            <ButtonLink to="/" variant="outline">
              Go to Wishmas
            </ButtonLink>
          }
        >
          The link may be incomplete, or it was replaced by a newer one. Check your email for the latest invitation, or ask the person who invited you to send a new one.
        </Unusable>
      )
    }
    return (
      <AuthPageFrame title="Your invitation">
        <ErrorState title="We couldn’t open this invitation" error={preview.error} onRetry={() => void preview.refetch()} />
      </AuthPageFrame>
    )
  }

  const invitation: InvitationPreview = preview.data
  const orgName = invitation.organizationName ?? 'this organization'

  if (declined) {
    return (
      <Unusable
        title="Invitation declined"
        action={
          <ButtonLink to={authStatus === 'authenticated' ? '/app' : '/'} variant="outline">
            Continue
          </ButtonLink>
        }
      >
        You declined the invitation to {orgName}. Nothing else will happen.
      </Unusable>
    )
  }

  switch (invitation.status) {
    case 'REVOKED':
      return (
        <Unusable title="This invitation was withdrawn">
          The person who invited you cancelled it. If you think that’s a mistake, ask them to send a new invitation.
        </Unusable>
      )
    case 'EXPIRED':
      return (
        <Unusable title="This invitation has expired">
          It was valid until {longDate(invitation.expiresAt)}. Ask {invitation.invitedBy ?? 'the person who invited you'} to send you a new one.
        </Unusable>
      )
    case 'DECLINED':
      return <Unusable title="Invitation declined">This invitation to {orgName} was declined, so the link no longer works. Ask for a new invitation if you changed your mind.</Unusable>
    case 'ACCEPTED':
      return (
        <Unusable
          title="Invitation already used"
          action={
            authStatus === 'authenticated' ? (
              <ButtonLink to="/app/organizations">Go to your organizations</ButtonLink>
            ) : (
              <ButtonLink to={`/login?next=${encodeURIComponent('/app/organizations')}`}>Sign in</ButtonLink>
            )
          }
        >
          This invitation to {orgName} has already been accepted. Each link works only once.
        </Unusable>
      )
  }

  // ---- PENDING ----
  const signedIn = authStatus === 'authenticated' && user
  const isInvitedAccount = !!signedIn && maskEmail(user.email.trim().toLowerCase()) === invitation.invitedEmailHint
  const needsVerification = isInvitedAccount && !user.emailVerified

  const onAccept = () =>
    accept.mutate(undefined, {
      onSuccess: (result) => {
        toast.success(`You joined ${result.organizationName}`)
        void navigate(`/app/organizations/${result.organizationId}`, { replace: true })
      },
      onError: (error) => {
        if (error instanceof ApiClientError && error.status === 409) void preview.refetch()
      },
    })

  const onDecline = () =>
    decline.mutate(undefined, {
      onSuccess: () => {
        setConfirmDecline(false)
        setDeclined(true)
      },
      onError: () => setConfirmDecline(false),
    })

  const acceptError = accept.error
  const declineError = decline.error

  return (
    <AuthPageFrame title="You’re invited" description={`${invitation.invitedBy ?? 'Someone'} invited you to join ${orgName} on Wishmas.`}>
      <div className="flex flex-col gap-5">
        <div className="flex items-center gap-4">
          <OrganizationLogo name={orgName} type={invitation.type === 'PRIVATE_GROUP' ? 'PRIVATE_GROUP' : 'COMPANY'} src={invitation.organizationLogoUrl} size="md" />
          <div className="min-w-0">
            <p className="truncate text-subheading text-ink">{orgName}</p>
            {invitation.role && <Badge tone="gold">Joining as {roleLabels[invitation.role].toLowerCase()}</Badge>}
          </div>
        </div>

        {invitation.organizationDescription && <p className="whitespace-pre-line text-body text-ink-muted">{invitation.organizationDescription}</p>}

        <dl className="flex flex-col gap-2 rounded-control bg-surface-muted p-3 text-body-sm">
          <div className="flex gap-2">
            <dt className="flex items-center gap-1.5 text-ink-muted">
              <MailWarning className="size-4" aria-hidden="true" />
              Sent to
            </dt>
            <dd className="font-medium text-ink">{invitation.invitedEmailHint}</dd>
          </div>
          <div className="flex gap-2">
            <dt className="flex items-center gap-1.5 text-ink-muted">
              <CalendarClock className="size-4" aria-hidden="true" />
              Expires
            </dt>
            <dd className="font-medium text-ink">{longDate(invitation.expiresAt)}</dd>
          </div>
        </dl>

        {!signedIn && (
          <>
            <p className="text-body-sm text-ink-muted">
              To accept, sign in with the invited email address ({invitation.invitedEmailHint}), or create an account with it. You’ll come straight back here.
            </p>
            <div className="flex flex-col gap-3 sm:flex-row">
              <ButtonLink to={`/signup?next=${next}`} fullWidth>
                Create account
              </ButtonLink>
              <ButtonLink to={`/login?next=${next}`} variant="outline" fullWidth>
                Sign in
              </ButtonLink>
            </div>
          </>
        )}

        {signedIn && !isInvitedAccount && (
          <>
            <Alert tone="warning" title="This invitation is for a different email address">
              You’re signed in as <strong>{user.email}</strong>, but this invitation was sent to {invitation.invitedEmailHint}. Sign out and sign in with that address to accept it.
            </Alert>
            <Button
              variant="outline"
              fullWidth
              onClick={() => {
                void signOut()
              }}
            >
              Sign out and switch account
            </Button>
          </>
        )}

        {needsVerification && (
          <Alert tone="warning" title="Verify your email address first">
            Check your inbox for the confirmation link, or request a new one. Then come back to this page.
            <div className="mt-3">
              <ResendVerificationForm defaultEmail={user.email} />
            </div>
          </Alert>
        )}

        {signedIn && isInvitedAccount && !needsVerification && (
          <>
            {acceptError && (
              <Alert tone="danger" title="We couldn’t accept the invitation">
                {describeAuthError(acceptError)}
              </Alert>
            )}
            {declineError && (
              <Alert tone="danger" title="We couldn’t decline the invitation">
                {describeAuthError(declineError)}
              </Alert>
            )}
            <div className="flex flex-col gap-3 sm:flex-row">
              <Button size="lg" fullWidth isLoading={accept.isPending} disabled={decline.isPending} onClick={onAccept}>
                Accept invitation
              </Button>
              <Button size="lg" variant="outline" fullWidth disabled={accept.isPending} onClick={() => setConfirmDecline(true)}>
                Decline
              </Button>
            </div>
          </>
        )}

        <p className="flex items-start gap-2 text-caption text-ink-muted">
          <ShieldAlert className="mt-0.5 size-3.5 shrink-0" aria-hidden="true" />
          <span>
            Wasn’t expecting this? Just ignore it: nothing happens unless you accept. Never share this link; it only works once and only for the invited address.{' '}
            <Link to="/" className="underline underline-offset-2">
              Back to Wishmas
            </Link>
          </span>
        </p>
      </div>

      <ConfirmDialog
        open={confirmDecline}
        onClose={() => !decline.isPending && setConfirmDecline(false)}
        onConfirm={onDecline}
        isPending={decline.isPending}
        tone="danger"
        title="Decline this invitation?"
        description={`You won’t join ${orgName}, and this link will stop working. They would need to invite you again.`}
        confirmLabel="Decline"
      />
    </AuthPageFrame>
  )
}
