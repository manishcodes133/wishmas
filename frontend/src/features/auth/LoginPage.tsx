import { useMutation } from '@tanstack/react-query'
import { Link, Navigate, useSearchParams } from 'react-router'
import { Alert } from '@/components/feedback/Alert'
import { PasswordField } from '@/components/forms/PasswordField'
import { TextField } from '@/components/forms/TextField'
import { Button } from '@/components/ui/Button'
import { applyServerFieldErrors, useZodForm } from '@/lib/form'
import { ApiClientError } from '@/services/apiClient'
import { useAuth } from './authContext'
import { AuthPageFrame } from './AuthPageFrame'
import { describeAuthError } from './errors'
import { GoogleSignInButton } from './GoogleSignInButton'
import { safeNextPath } from './safeNext'
import { loginSchema, type LoginValues } from './schemas'

export function LoginPage() {
  const { status, signIn, signedOutReason } = useAuth()
  const [params] = useSearchParams()
  const next = safeNextPath(params.get('next'))
  const expired = params.get('reason') === 'expired' || signedOutReason === 'expired'

  const form = useZodForm(loginSchema, { defaultValues: { email: '', password: '' } })
  const login = useMutation({
    mutationFn: (values: LoginValues) => signIn(values.email, values.password),
    onError: (error) => {
      if (error instanceof ApiClientError) applyServerFieldErrors(form, error)
    },
  })

  // Already signed in (or just did): continue to where the user was heading.
  if (status === 'authenticated') return <Navigate to={next} replace />

  const { errors } = form.formState
  return (
    <AuthPageFrame
      title="Sign in"
      description="Welcome back. Sign in to see your events and your Secret Santa."
      footer={
        <>
          New to Wishmas?{' '}
          <Link to={params.get('next') ? `/signup?next=${encodeURIComponent(next)}` : '/signup'} className="font-medium text-primary underline-offset-2 hover:underline">
            Create an account
          </Link>
        </>
      }
    >
      <GoogleSignInButton />
      <form noValidate onSubmit={form.handleSubmit((values) => login.mutate(values))} className="flex flex-col gap-5">
        {expired && !login.isError && (
          <Alert tone="warning" title="Your session has ended">
            For your security you were signed out. Sign in again to continue.
          </Alert>
        )}
        {login.isError && !errors.email && !errors.password && (
          <Alert tone="danger" title="We couldn’t sign you in">
            {describeAuthError(login.error)}
          </Alert>
        )}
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
        <div className="flex flex-col gap-2">
          <PasswordField label="Password" autoComplete="current-password" required error={errors.password?.message} {...form.register('password')} />
          <Link to="/forgot-password" className="self-end text-body-sm font-medium text-primary underline-offset-2 hover:underline">
            Forgot your password?
          </Link>
        </div>
        <Button type="submit" size="lg" fullWidth isLoading={login.isPending}>
          Sign in
        </Button>
      </form>
    </AuthPageFrame>
  )
}
