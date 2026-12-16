import { useQuery } from '@tanstack/react-query'
import { MailCheck } from 'lucide-react'
import { useEffect } from 'react'
import { Link, useSearchParams } from 'react-router'
import { Alert } from '@/components/feedback/Alert'
import { LoadingState } from '@/components/feedback/LoadingState'
import { ButtonLink } from '@/components/ui/Button'
import { ApiClientError } from '@/services/apiClient'
import * as authApi from './api'
import { useAuth } from './authContext'
import { AuthPageFrame } from './AuthPageFrame'
import { describeAuthError } from './errors'
import { ResendVerificationForm } from './ResendVerification'

/** Landing page for the link in the verification email (`/verify-email?token=…`). */
export function VerifyEmailPage() {
  const [params] = useSearchParams()
  const token = params.get('token')
  const { status, user, updateUser } = useAuth()

  // A query (not an effect + mutation) so React StrictMode's double mount cannot spend the
  // single-use token twice: both mounts share one request and one cached outcome.
  const verification = useQuery({
    queryKey: ['verify-email', token],
    queryFn: () => authApi.verifyEmail(token ?? ''),
    enabled: !!token,
    retry: false,
    staleTime: Infinity,
    gcTime: Infinity,
  })

  const verifiedNow = verification.isSuccess
  useEffect(() => {
    // Someone is signed in on this browser: reflect the change immediately, no re-login needed.
    if (verifiedNow && user && !user.emailVerified) updateUser({ ...user, emailVerified: true })
  }, [verifiedNow, user, updateUser])

  if (!token) {
    return (
      <AuthPageFrame title="Verify your email" description="Open the link in the email we sent you to confirm your address.">
        <div className="flex flex-col gap-5">
          <span className="flex size-12 items-center justify-center rounded-full bg-secondary-soft text-primary">
            <MailCheck className="size-6" aria-hidden="true" />
          </span>
          <p className="text-body-sm text-ink-muted">No email? Enter your address and we’ll send a new link.</p>
          <ResendVerificationForm defaultEmail={user?.email} />
        </div>
      </AuthPageFrame>
    )
  }

  if (verification.isPending) {
    return (
      <AuthPageFrame title="Verifying your email">
        <LoadingState label="Confirming your email address…" />
      </AuthPageFrame>
    )
  }

  if (verification.isSuccess) {
    return (
      <AuthPageFrame title="Email verified" description="Thanks. Your address is confirmed.">
        <div className="flex flex-col gap-5">
          <Alert tone="success" title="You’re all set">
            You can now join events, build your wishlist and take part in the exchange.
          </Alert>
          <ButtonLink to={status === 'authenticated' ? '/app' : '/login'} size="lg" fullWidth>
            {status === 'authenticated' ? 'Continue to Wishmas' : 'Sign in'}
          </ButtonLink>
        </div>
      </AuthPageFrame>
    )
  }

  const expired = verification.error instanceof ApiClientError && verification.error.code === 'TOKEN_EXPIRED'
  return (
    <AuthPageFrame
      title={expired ? 'This link has expired' : 'This link can’t be used'}
      description="Verification links work once and expire after 24 hours."
      footer={
        <>
          Already verified?{' '}
          <Link to="/login" className="font-medium text-primary underline-offset-2 hover:underline">
            Sign in
          </Link>
        </>
      }
    >
      <div className="flex flex-col gap-5">
        <Alert tone="warning">{describeAuthError(verification.error)}</Alert>
        <ResendVerificationForm defaultEmail={user?.email} />
      </div>
    </AuthPageFrame>
  )
}
