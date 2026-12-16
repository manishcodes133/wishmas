import { useMutation } from '@tanstack/react-query'
import { Link } from 'react-router'
import { Alert } from '@/components/feedback/Alert'
import { TextField } from '@/components/forms/TextField'
import { Button } from '@/components/ui/Button'
import { useZodForm } from '@/lib/form'
import * as authApi from './api'
import { AuthPageFrame } from './AuthPageFrame'
import { describeAuthError } from './errors'
import { emailOnlySchema, type EmailOnlyValues } from './schemas'

export function ForgotPasswordPage() {
  const form = useZodForm(emailOnlySchema, { defaultValues: { email: '' } })
  const request = useMutation({ mutationFn: (values: EmailOnlyValues) => authApi.forgotPassword(values.email) })

  return (
    <AuthPageFrame
      title="Reset your password"
      description="Enter the email you signed up with and we’ll send you a link to choose a new password."
      footer={
        <Link to="/login" className="font-medium text-primary underline-offset-2 hover:underline">
          Back to sign in
        </Link>
      }
    >
      {request.isSuccess ? (
        // The same message is shown whether or not an account exists, so this page cannot be used to find out who has one.
        <Alert tone="success" title="Check your email">
          If an account exists for <strong className="font-semibold">{form.getValues('email')}</strong>, a reset link is on its way. It works
          once and expires in 1 hour.
        </Alert>
      ) : (
        <form noValidate onSubmit={form.handleSubmit((values) => request.mutate(values))} className="flex flex-col gap-5">
          {request.isError && <Alert tone="danger">{describeAuthError(request.error)}</Alert>}
          <TextField
            label="Email"
            type="email"
            autoComplete="email"
            inputMode="email"
            autoCapitalize="none"
            spellCheck={false}
            required
            error={form.formState.errors.email?.message}
            {...form.register('email')}
          />
          <Button type="submit" size="lg" fullWidth isLoading={request.isPending}>
            Send reset link
          </Button>
        </form>
      )}
    </AuthPageFrame>
  )
}
