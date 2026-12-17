import { useMutation } from '@tanstack/react-query'
import { MailCheck } from 'lucide-react'
import { Link, Navigate, useSearchParams } from 'react-router'
import { Alert } from '@/components/feedback/Alert'
import { Checkbox } from '@/components/forms/Checkbox'
import { PasswordField } from '@/components/forms/PasswordField'
import { TextField } from '@/components/forms/TextField'
import { Button, ButtonLink } from '@/components/ui/Button'
import { applyServerFieldErrors, useZodForm } from '@/lib/form'
import { ApiClientError } from '@/services/apiClient'
import * as authApi from './api'
import { useAuth } from './authContext'
import { AuthPageFrame } from './AuthPageFrame'
import { GoogleSignInButton } from './GoogleSignInButton'
import { describeAuthError } from './errors'
import { safeNextPath } from './safeNext'
import { PASSWORD_MIN_LENGTH, registerSchema, type RegisterValues } from './schemas'
import { ResendVerificationForm } from './ResendVerification'

export function RegisterPage() {
  const { status } = useAuth()
  const [params] = useSearchParams()
  // Where to continue after sign-in (e.g. back to an invitation). Validated: same-site paths only.
  const next = params.get('next') ? safeNextPath(params.get('next')) : null
  const loginPath = next ? `/login?next=${encodeURIComponent(next)}` : '/login'
  const form = useZodForm(registerSchema, {
    defaultValues: { fullName: '', email: '', password: '', confirmPassword: '', acceptTerms: false },
  })

  const register = useMutation({
    mutationFn: (values: RegisterValues) => authApi.register(values),
    onError: (error) => {
      if (!(error instanceof ApiClientError)) return
      const mapped = applyServerFieldErrors(form, error)
      if (!mapped && error.code === 'CONFLICT') {
        form.setError('email', { type: 'server', message: 'An account with this email already exists. Try signing in instead.' })
      }
    },
  })

  if (status === 'authenticated') return <Navigate to={next ?? '/app'} replace />

  if (register.isSuccess) {
    return (
      <AuthPageFrame title="Check your email" description="One more step before you can join events.">
        <div className="flex flex-col gap-5">
          <span className="flex size-12 items-center justify-center rounded-full bg-secondary-soft text-primary">
            <MailCheck className="size-6" aria-hidden="true" />
          </span>
          <p className="text-body text-ink">
            We sent a confirmation link to <strong className="font-semibold">{register.data.email}</strong>. Open it to verify your
            address. The link works once and expires in 24 hours.
          </p>
          <p className="text-body-sm text-ink-muted">
            You can already sign in, but joining events and other participation stays locked until your email is verified.
          </p>
          <ButtonLink to={loginPath} fullWidth>
            Go to sign in
          </ButtonLink>
          <details className="text-body-sm">
            <summary className="cursor-pointer font-medium text-primary">Didn’t get the email?</summary>
            <div className="mt-4">
              <ResendVerificationForm defaultEmail={register.data.email} />
            </div>
          </details>
        </div>
      </AuthPageFrame>
    )
  }

  const { errors } = form.formState
  const formLevelError = register.isError && register.error instanceof ApiClientError && register.error.fieldErrors.length === 0 && register.error.code !== 'CONFLICT'

  return (
    <AuthPageFrame
      title="Create your account"
      description="One account for every organization, group and event you join."
      footer={
        <>
          Already have an account?{' '}
          <Link to={loginPath} className="font-medium text-primary underline-offset-2 hover:underline">
            Sign in
          </Link>
        </>
      }
    >
      <GoogleSignInButton />
      <form noValidate onSubmit={form.handleSubmit((values) => register.mutate(values))} className="flex flex-col gap-5">
        {formLevelError && (
          <Alert tone="danger" title="We couldn’t create your account">
            {describeAuthError(register.error)}
          </Alert>
        )}
        <TextField label="Full name" autoComplete="name" required error={errors.fullName?.message} {...form.register('fullName')} />
        <TextField
          label="Email"
          type="email"
          autoComplete="email"
          inputMode="email"
          autoCapitalize="none"
          spellCheck={false}
          required
          error={errors.email?.message}
          {...form.register('email')}
        />
        <PasswordField
          label="Password"
          autoComplete="new-password"
          required
          hint={`At least ${PASSWORD_MIN_LENGTH} characters. A few random words make a strong passphrase.`}
          error={errors.password?.message}
          {...form.register('password')}
        />
        <PasswordField label="Confirm password" autoComplete="new-password" required error={errors.confirmPassword?.message} {...form.register('confirmPassword')} />
        <Checkbox
          label="I accept the Wishmas terms of use"
          error={errors.acceptTerms?.message}
          {...form.register('acceptTerms')}
        />
        <Button type="submit" size="lg" fullWidth isLoading={register.isPending}>
          Create account
        </Button>
      </form>
    </AuthPageFrame>
  )
}
