import { useEffect } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { SelectField } from '@/components/forms/SelectField'
import { TextareaField } from '@/components/forms/TextareaField'
import { TextField } from '@/components/forms/TextField'
import { Button } from '@/components/ui/Button'
import { applyServerFieldErrors, useZodForm } from '@/lib/form'
import { ApiClientError } from '@/services/apiClient'
import { describeAuthError } from '@/features/auth/errors'
import { typeDescriptions, typeOptions, visibilityDescriptions, visibilityOptions } from './labels'
import { organizationSchema, type OrganizationValues } from './schemas'
import type { OrganizationInput } from './types'

/**
 * The create and edit form. `lockTypeAndVisibility` is shown to admins, who may not change those two
 * fields; the server enforces the same rule, this only avoids offering a control that would fail.
 */
export function OrganizationForm({
  defaultValues,
  submitLabel,
  onSubmit,
  isPending,
  error,
  lockTypeAndVisibility = false,
  onCancel,
}: {
  defaultValues: OrganizationValues
  submitLabel: string
  onSubmit: (values: OrganizationInput) => void
  isPending: boolean
  error: unknown
  lockTypeAndVisibility?: boolean
  onCancel?: () => void
}) {
  const form = useZodForm(organizationSchema, { defaultValues })
  const { errors } = form.formState
  const type = form.watch('type')
  const visibility = form.watch('visibility')

  // Server field errors (e.g. a rejected link) land on their fields; anything else shows above the form.
  const submit = form.handleSubmit((values) => onSubmit(values))
  const mapped = error instanceof ApiClientError && error.fieldErrors.length > 0
  const { setError } = form
  useEffect(() => {
    if (error instanceof ApiClientError) applyServerFieldErrors({ setError }, error)
  }, [error, setError])

  return (
    <form noValidate onSubmit={submit} className="flex flex-col gap-5">
      {!!error && !mapped && (
        <Alert tone="danger" title="We couldn’t save the organization">
          {describeAuthError(error)}
        </Alert>
      )}
      <TextField label="Name" required autoComplete="organization" error={errors.name?.message} {...form.register('name')} />
      <SelectField
        label="Type"
        required
        options={typeOptions}
        hint={typeDescriptions[type]}
        disabled={lockTypeAndVisibility}
        error={errors.type?.message}
        {...form.register('type')}
      />
      <TextareaField
        label="Description"
        optional
        rows={4}
        maxLength={1000}
        showCount
        error={errors.description?.message}
        {...form.register('description')}
      />
      <SelectField
        label="Visibility"
        options={visibilityOptions}
        hint={lockTypeAndVisibility ? 'Only the owner can change the type and visibility.' : visibilityDescriptions[visibility]}
        disabled={lockTypeAndVisibility}
        error={errors.visibility?.message}
        {...form.register('visibility')}
      />
      <div className="grid gap-5 sm:grid-cols-2">
        <TextField
          label="Logo link"
          optional
          type="url"
          inputMode="url"
          placeholder="https://"
          hint="A link to an image, starting with https://"
          error={errors.logoUrl?.message}
          {...form.register('logoUrl')}
        />
        <TextField
          label="Website"
          optional
          type="url"
          inputMode="url"
          placeholder="https://"
          error={errors.websiteUrl?.message}
          {...form.register('websiteUrl')}
        />
      </div>
      <TextField
        label="Contact email"
        optional
        type="email"
        inputMode="email"
        hint="Shown to members only."
        error={errors.contactEmail?.message}
        {...form.register('contactEmail')}
      />
      <div className="flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">
        {onCancel && (
          <Button type="button" variant="ghost" onClick={onCancel}>
            Cancel
          </Button>
        )}
        <Button type="submit" isLoading={isPending}>
          {submitLabel}
        </Button>
      </div>
    </form>
  )
}
