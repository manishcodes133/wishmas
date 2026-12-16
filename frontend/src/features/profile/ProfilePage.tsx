import { useMutation } from '@tanstack/react-query'
import { ImagePlus, LogOut, Trash2 } from 'lucide-react'
import { useMemo, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { Alert } from '@/components/feedback/Alert'
import { useToast } from '@/components/feedback/useToast'
import { Checkbox } from '@/components/forms/Checkbox'
import { PasswordField } from '@/components/forms/PasswordField'
import { SelectField } from '@/components/forms/SelectField'
import { PageHeader } from '@/components/layout/PageHeader'
import { Avatar } from '@/components/ui/Avatar'
import { Button, ButtonLink } from '@/components/ui/Button'
import { Card, CardHeader } from '@/components/ui/Card'
import * as authApi from '@/features/auth/api'
import { useAuth, useCurrentUser } from '@/features/auth/authContext'
import { describeAuthError } from '@/features/auth/errors'
import { ResendVerificationForm } from '@/features/auth/ResendVerification'
import {
  changePasswordSchema,
  PASSWORD_MIN_LENGTH,
  preferencesSchema,
  type ChangePasswordValues,
  type PreferencesValues,
} from '@/features/auth/schemas'
import { applyServerFieldErrors, useZodForm } from '@/lib/form'
import { ApiClientError } from '@/services/apiClient'
import { formatBytes } from '@/utils/files'
import { useAvatarUrl } from './useAvatarUrl'

const MAX_AVATAR_BYTES = 2 * 1024 * 1024
const AVATAR_TYPES = ['image/png', 'image/jpeg']

function timeZoneOptions(current: string) {
  let zones: string[] = []
  try {
    zones = Intl.supportedValuesOf('timeZone')
  } catch {
    zones = []
  }
  const all = new Set(['UTC', ...zones, current])
  return [...all].sort().map((zone) => ({ value: zone, label: zone.replaceAll('_', ' ') }))
}

/* ----------------------------- Picture ----------------------------- */

function PictureSection() {
  const user = useCurrentUser()
  const { updateUser } = useAuth()
  const toast = useToast()
  const avatarUrl = useAvatarUrl(user)
  const input = useRef<HTMLInputElement>(null)
  const [fileError, setFileError] = useState<string | null>(null)

  const upload = useMutation({
    mutationFn: authApi.uploadAvatar,
    onSuccess: (profile) => {
      updateUser(profile)
      toast.success('Profile picture updated')
    },
    onError: (error) => setFileError(describeAuthError(error)),
  })
  const remove = useMutation({
    mutationFn: authApi.deleteAvatar,
    onSuccess: (profile) => {
      updateUser(profile)
      toast.success('Profile picture removed')
    },
    onError: (error) => setFileError(describeAuthError(error)),
  })

  const onPick = (file: File | undefined) => {
    setFileError(null)
    if (!file) return
    if (!AVATAR_TYPES.includes(file.type)) return setFileError('Choose a PNG or JPEG image.')
    if (file.size > MAX_AVATAR_BYTES) return setFileError(`Image must be ${formatBytes(MAX_AVATAR_BYTES)} or smaller.`)
    upload.mutate(file)
  }

  return (
    <Card>
      <CardHeader title="Profile picture" description="Shown to people in your organizations. PNG or JPEG, up to 2 MB." />
      <div className="flex flex-wrap items-center gap-5">
        <Avatar name={user.effectiveName} src={avatarUrl} size="xl" />
        <div className="flex flex-col gap-2">
          <div className="flex flex-wrap gap-2">
            <Button variant="outline" leftIcon={<ImagePlus className="size-4" aria-hidden="true" />} isLoading={upload.isPending} onClick={() => input.current?.click()}>
              {user.hasAvatar ? 'Change picture' : 'Upload picture'}
            </Button>
            {user.hasAvatar && (
              <Button variant="ghost" leftIcon={<Trash2 className="size-4" aria-hidden="true" />} isLoading={remove.isPending} onClick={() => remove.mutate()}>
                Remove
              </Button>
            )}
          </div>
          {fileError && (
            <p role="alert" className="text-helper font-medium text-danger">
              {fileError}
            </p>
          )}
        </div>
        <input
          ref={input}
          type="file"
          accept={AVATAR_TYPES.join(',')}
          className="sr-only"
          aria-label="Choose a profile picture"
          tabIndex={-1}
          onChange={(event) => {
            onPick(event.target.files?.[0])
            event.target.value = '' // allow choosing the same file again
          }}
        />
      </div>
    </Card>
  )
}

/* ------------------------------ Details ----------------------------- */

function DetailsSection() {
  return (
    <Card>
      <CardHeader title="Your profile" description="Name, display name, username, bio, phone and language." />
      <ButtonLink to="/app/profile/edit" variant="outline">
        Edit your profile
      </ButtonLink>
    </Card>
  )
}

function VerificationSection() {
  const user = useCurrentUser()
  if (user.emailVerified) return null
  return (
    <Card variant="festive">
      <CardHeader title="Verify your email" description="Joining events and other participation stays locked until your address is confirmed." />
      <ResendVerificationForm defaultEmail={user.email} />
    </Card>
  )
}

/* ---------------------------- Preferences --------------------------- */

function PreferencesSection() {
  const user = useCurrentUser()
  const { updateUser } = useAuth()
  const toast = useToast()
  const zones = useMemo(() => timeZoneOptions(user.preferences.timeZone), [user.preferences.timeZone])
  const form = useZodForm(preferencesSchema, { defaultValues: user.preferences })

  const save = useMutation({
    mutationFn: (values: PreferencesValues) => authApi.updatePreferences(values),
    onSuccess: (profile) => {
      updateUser(profile)
      form.reset(profile.preferences)
      toast.success('Preferences saved')
    },
    onError: (error) => {
      if (error instanceof ApiClientError) applyServerFieldErrors(form, error)
    },
  })
  const { errors, isDirty } = form.formState

  return (
    <Card>
      <CardHeader title="Preferences" description="How and when Wishmas contacts you." />
      <form noValidate onSubmit={form.handleSubmit((values) => save.mutate(values))} className="flex flex-col gap-4">
        {save.isError && !(save.error instanceof ApiClientError && save.error.fieldErrors.length > 0) && <Alert tone="danger">{describeAuthError(save.error)}</Alert>}
        <SelectField label="Time zone" options={zones} hint="Used to show event dates and times." error={errors.timeZone?.message} {...form.register('timeZone')} />
        <Checkbox label="Email notifications" description="Updates about events you take part in." {...form.register('emailNotifications')} />
        <Checkbox label="Reminder emails" description="Nudges before wishlist deadlines and exchange day." {...form.register('reminderEmails')} />
        <div>
          <Button type="submit" isLoading={save.isPending} disabled={!isDirty}>
            Save preferences
          </Button>
        </div>
      </form>
    </Card>
  )
}

/* ------------------------------ Password ---------------------------- */

function PasswordSection() {
  const toast = useToast()
  const form = useZodForm(changePasswordSchema, { defaultValues: { currentPassword: '', password: '', confirmPassword: '' } })

  const change = useMutation({
    mutationFn: (values: ChangePasswordValues) => authApi.changePassword(values.currentPassword, values.password, values.confirmPassword),
    onSuccess: () => {
      form.reset()
      toast.success('Password changed', 'You were signed out on your other devices.')
    },
    onError: (error) => {
      if (error instanceof ApiClientError) applyServerFieldErrors(form, error)
    },
  })
  const { errors } = form.formState

  return (
    <Card>
      <CardHeader title="Password" description="Changing it signs you out everywhere except this device." />
      <form noValidate onSubmit={form.handleSubmit((values) => change.mutate(values))} className="flex flex-col gap-5">
        {change.isError && !(change.error instanceof ApiClientError && change.error.fieldErrors.length > 0) && <Alert tone="danger">{describeAuthError(change.error)}</Alert>}
        <PasswordField label="Current password" autoComplete="current-password" required error={errors.currentPassword?.message} {...form.register('currentPassword')} />
        <PasswordField
          label="New password"
          autoComplete="new-password"
          required
          hint={`At least ${PASSWORD_MIN_LENGTH} characters.`}
          error={errors.password?.message}
          {...form.register('password')}
        />
        <PasswordField label="Confirm new password" autoComplete="new-password" required error={errors.confirmPassword?.message} {...form.register('confirmPassword')} />
        <div>
          <Button type="submit" isLoading={change.isPending}>
            Change password
          </Button>
        </div>
      </form>
    </Card>
  )
}

/* -------------------------------- Page ------------------------------ */

export function ProfilePage() {
  const { signOut } = useAuth()
  const navigate = useNavigate()

  return (
    <>
      <PageHeader title="Settings" description="Your picture, email verification, password and how Wishmas contacts you." />
      <div className="flex max-w-3xl flex-col gap-6">
        <VerificationSection />
        <PictureSection />
        <DetailsSection />
        <PreferencesSection />
        <PasswordSection />
        <Card>
          <CardHeader title="Sign out" description="End your session on this device." />
          <Button
            variant="outline"
            leftIcon={<LogOut className="size-4" aria-hidden="true" />}
            onClick={() => {
              navigate('/')
              void signOut()
            }}
          >
            Sign out
          </Button>
        </Card>
      </div>
    </>
  )
}
