import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useEffect } from 'react'
import { useNavigate } from 'react-router'
import { Alert } from '@/components/feedback/Alert'
import { ErrorState } from '@/components/feedback/ErrorState'
import { Skeleton } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { SelectField } from '@/components/forms/SelectField'
import { TextareaField } from '@/components/forms/TextareaField'
import { TextField } from '@/components/forms/TextField'
import { PageHeader } from '@/components/layout/PageHeader'
import { Button } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import * as authApi from '@/features/auth/api'
import { useAuth } from '@/features/auth/authContext'
import { describeAuthError } from '@/features/auth/errors'
import { applyServerFieldErrors, useZodForm } from '@/lib/form'
import { ApiClientError } from '@/services/apiClient'
import * as api from './api'
import { profileKey, useMyProfile } from './hooks'
import { languageOptions, profileFormSchema, type ProfileFormValues } from './schemas'
import type { Profile } from './types'

function timeZoneOptions(current: string) {
  let zones: string[] = []
  try {
    zones = Intl.supportedValuesOf('timeZone')
  } catch {
    zones = []
  }
  return [...new Set(['UTC', ...zones, current])].sort().map((zone) => ({ value: zone, label: zone.replaceAll('_', ' ') }))
}

function toValues(profile: Profile): ProfileFormValues {
  return {
    firstName: profile.firstName ?? '',
    lastName: profile.lastName ?? '',
    displayName: profile.displayName ?? '',
    username: profile.username ?? '',
    phoneNumber: profile.phoneNumber ?? '',
    bio: profile.bio ?? '',
    timeZone: profile.timeZone,
    preferredLanguage: profile.preferredLanguage,
  }
}

function ProfileForm({ profile }: { profile: Profile }) {
  const navigate = useNavigate()
  const toast = useToast()
  const client = useQueryClient()
  const { updateUser } = useAuth()
  const form = useZodForm(profileFormSchema, { defaultValues: toValues(profile) })
  const { errors } = form.formState
  const { setError } = form

  const save = useMutation({
    mutationFn: api.updateMyProfile,
    onSuccess: async (saved) => {
      client.setQueryData(profileKey, saved)
      // The header and menus read the account, so refresh it too (name, display name, time zone).
      updateUser(await authApi.fetchMe())
      toast.success('Profile updated')
      navigate('/app/profile')
    },
  })

  useEffect(() => {
    if (save.error instanceof ApiClientError) applyServerFieldErrors({ setError }, save.error)
  }, [save.error, setError])
  const formError = save.error && !(save.error instanceof ApiClientError && save.error.fieldErrors.length > 0)

  return (
    <Card padding="lg" className="max-w-2xl">
      <form noValidate onSubmit={form.handleSubmit((values) => save.mutate(values))} className="flex flex-col gap-5">
        {formError && (
          <Alert tone="danger" title="We couldn’t save your profile">
            {describeAuthError(save.error)}
          </Alert>
        )}
        <div className="grid gap-5 sm:grid-cols-2">
          <TextField label="First name" required autoComplete="given-name" error={errors.firstName?.message} {...form.register('firstName')} />
          <TextField label="Last name" optional autoComplete="family-name" error={errors.lastName?.message} {...form.register('lastName')} />
        </div>
        <div className="grid gap-5 sm:grid-cols-2">
          <TextField
            label="Display name"
            optional
            hint="Shown instead of your full name."
            error={errors.displayName?.message}
            {...form.register('displayName')}
          />
          <TextField
            label="Username"
            optional
            autoComplete="username"
            autoCapitalize="none"
            spellCheck={false}
            hint="3–30 letters, numbers, dots, dashes or underscores."
            error={errors.username?.message}
            {...form.register('username')}
          />
        </div>
        <TextField label="Email" value={profile.email} readOnly disabled hint="Changing your email needs a verification step, which isn’t available yet." />
        <TextField
          label="Phone"
          optional
          type="tel"
          autoComplete="tel"
          hint="Only you can see this."
          error={errors.phoneNumber?.message}
          {...form.register('phoneNumber')}
        />
        <TextareaField label="Bio" optional rows={4} maxLength={500} showCount error={errors.bio?.message} {...form.register('bio')} />
        <div className="grid gap-5 sm:grid-cols-2">
          <SelectField label="Time zone" required options={timeZoneOptions(profile.timeZone)} error={errors.timeZone?.message} {...form.register('timeZone')} />
          <SelectField
            label="Language"
            required
            options={languageOptions.some((l) => l.value === profile.preferredLanguage) ? languageOptions : [...languageOptions, { value: profile.preferredLanguage, label: profile.preferredLanguage }]}
            error={errors.preferredLanguage?.message}
            {...form.register('preferredLanguage')}
          />
        </div>
        <div className="flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">
          <Button type="button" variant="ghost" onClick={() => navigate('/app/profile')}>
            Cancel
          </Button>
          <Button type="submit" isLoading={save.isPending}>
            Save profile
          </Button>
        </div>
      </form>
    </Card>
  )
}

export function EditProfilePage() {
  const { data: profile, isPending, isError, error, refetch } = useMyProfile()
  return (
    <>
      <PageHeader title="Edit profile" breadcrumbs={[{ label: 'Profile', to: '/app/profile' }, { label: 'Edit' }]} />
      {isPending && <Skeleton className="h-96 w-full max-w-2xl" />}
      {isError && <ErrorState title="We couldn’t load your profile" error={error} onRetry={() => void refetch()} />}
      {profile && <ProfileForm profile={profile} />}
    </>
  )
}
