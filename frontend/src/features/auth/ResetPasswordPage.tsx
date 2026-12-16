import { useMutation, useQuery } from '@tanstack/react-query'
import { Link, useSearchParams } from 'react-router'
import { Alert } from '@/components/feedback/Alert'
import { LoadingState } from '@/components/feedback/LoadingState'
import { PasswordField } from '@/components/forms/PasswordField'
import { Button, ButtonLink } from '@/components/ui/Button'
import { applyServerFieldErrors, useZodForm } from '@/lib/form'
import { ApiClientError } from '@/services/apiClient'
import * as authApi from './api'
import { AuthPageFrame } from './AuthPageFrame'
import { describeAuthError } from './errors'
import { PASSWORD_MIN_LENGTH, resetPasswordSchema, type ResetPasswordValues } from './schemas'

/** Landing page for the link in the reset email (`/reset-password?token=…`). */
export function ResetPasswordPage() {
  const [params] = useSearchParams()
  const token = params.get('token') ?? ''

  // Tell the user right away if the link is already dead, before they type a new password.
  const check = useQuery({
    queryKey: ['reset-token', token],
    queryFn: () => authApi.validateResetToken(token),
    enabled: !!token,
    retry: false,
    staleTime: Infinity,
  })

  const form = useZodForm(resetPasswordSchema, { defaultValues: { password: '', confirmPassword: '' } })
  const reset = useMutation({
    mutationFn: (values: ResetPasswordValues) => authApi.resetPassword(token, values.password, values.confirmPassword),
    onError: (error) => {
      if (error instanceof ApiClientError) applyServerFieldErrors(form, error)
    },
  })

  if (!token || check.isError) {
    const expired = check.error instanceof ApiClientError && check.error.code === 'TOKEN_EXPIRED'
    return (
      <AuthPageFrame
        title={expired ? 'This link has expired' : 'This link can’t be used'}
        description="Password reset links work once and expire after 1 hour."
      >
        <div className="flex flex-col gap-5">
          <Alert tone="warning">{token ? describeAuthError(check.error) : 'The reset link is missing or incomplete.'}</Alert>
          <ButtonLink to="/forgot-password" size="lg" fullWidth>
            Request a new link
          </ButtonLink>
        </div>
      </AuthPageFrame>
    )
  }

  if (check.isPending) {
    return (
      <AuthPageFrame title="Choose a new password">
        <LoadingState label="Checking your link…" />
      </AuthPageFrame>
    )
  }

  if (reset.isSuccess) {
    return (
      <AuthPageFrame title="Password updated">
        <div className="flex flex-col gap-5">
          <Alert tone="success" title="Your password has been changed">
            For your security you’ve been signed out everywhere. Sign in with your new password.
          </Alert>
          <ButtonLink to="/login" size="lg" fullWidth>
            Sign in
          </ButtonLink>
        </div>
      </AuthPageFrame>
    )
  }

  const { errors } = form.formState
  const serverMessage = reset.isError && !(reset.error instanceof ApiClientError && reset.error.fieldErrors.length > 0)
  return (
    <AuthPageFrame
      title="Choose a new password"
      description="Pick something you don’t use anywhere else."
      footer={
        <Link to="/login" className="font-medium text-primary underline-offset-2 hover:underline">
          Back to sign in
        </Link>
      }
    >
      <form noValidate onSubmit={form.handleSubmit((values) => reset.mutate(values))} className="flex flex-col gap-5">
        {serverMessage && <Alert tone="danger">{describeAuthError(reset.error)}</Alert>}
        <PasswordField
          label="New password"
          autoComplete="new-password"
          required
          hint={`At least ${PASSWORD_MIN_LENGTH} characters.`}
          error={errors.password?.message}
          {...form.register('password')}
        />
        <PasswordField label="Confirm new password" autoComplete="new-password" required error={errors.confirmPassword?.message} {...form.register('confirmPassword')} />
        <Button type="submit" size="lg" fullWidth isLoading={reset.isPending}>
          Change password
        </Button>
      </form>
    </AuthPageFrame>
  )
}
