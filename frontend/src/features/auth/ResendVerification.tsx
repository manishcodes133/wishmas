import { useMutation } from '@tanstack/react-query'
import { Alert } from '@/components/feedback/Alert'
import { TextField } from '@/components/forms/TextField'
import { Button } from '@/components/ui/Button'
import { useZodForm } from '@/lib/form'
import * as authApi from './api'
import { describeAuthError } from './errors'
import { emailOnlySchema, type EmailOnlyValues } from './schemas'

/** Asks for a fresh verification link. The answer is generic: it never reveals whether the address exists. */
export function ResendVerificationForm({ defaultEmail = '' }: { defaultEmail?: string }) {
  const form = useZodForm(emailOnlySchema, { defaultValues: { email: defaultEmail } })
  const resend = useMutation({ mutationFn: (values: EmailOnlyValues) => authApi.resendVerification(values.email) })

  if (resend.isSuccess) {
    return (
      <Alert tone="success" title="Check your inbox">
        If that address has an unverified account, a new link is on its way. It can take a minute to arrive.
      </Alert>
    )
  }

  return (
    <form noValidate onSubmit={form.handleSubmit((values) => resend.mutate(values))} className="flex flex-col gap-4">
      {resend.isError && <Alert tone="danger">{describeAuthError(resend.error)}</Alert>}
      <TextField
        label="Email"
        type="email"
        autoComplete="email"
        autoCapitalize="none"
        spellCheck={false}
        required
        error={form.formState.errors.email?.message}
        {...form.register('email')}
      />
      <Button type="submit" variant="outline" isLoading={resend.isPending}>
        Send a new link
      </Button>
    </form>
  )
}
