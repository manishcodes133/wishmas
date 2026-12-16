import { z } from 'zod'

const safeText = /^[^\p{Cc}<>]*$/u
const multiline = /^[^<>\p{Cc}]*(?:[\r\n]+[^<>\p{Cc}]*)*$/u

/** Mirrors the backend rules for fast feedback; the backend is the authority. E-mail is not editable here. */
export const profileFormSchema = z.object({
  firstName: z.string().trim().min(1, 'Enter your first name').max(50, 'First name is too long').regex(safeText, 'First name contains invalid characters'),
  lastName: z.string().trim().max(50, 'Last name is too long').regex(safeText, 'Last name contains invalid characters'),
  displayName: z.string().trim().max(50, 'Display name is too long').regex(safeText, 'Display name contains invalid characters'),
  username: z
    .string()
    .trim()
    .refine((value) => value === '' || /^[A-Za-z0-9][A-Za-z0-9_.-]{2,29}$/.test(value), 'Use 3–30 letters, numbers, dots, dashes or underscores'),
  phoneNumber: z
    .string()
    .trim()
    .refine((value) => value === '' || /^\+?[0-9 ()\-.]{7,20}$/.test(value), 'Enter a valid phone number'),
  bio: z.string().trim().max(500, 'Bio must be 500 characters or fewer').regex(multiline, 'Bio contains invalid characters'),
  timeZone: z.string().min(1, 'Choose a time zone'),
  preferredLanguage: z.string().regex(/^[a-z]{2,3}(-[A-Za-z0-9]{2,8})?$/, 'Choose a language'),
})
export type ProfileFormValues = z.infer<typeof profileFormSchema>

export const languageOptions = [
  { value: 'en', label: 'English' },
  { value: 'es', label: 'Español' },
  { value: 'fr', label: 'Français' },
  { value: 'de', label: 'Deutsch' },
  { value: 'it', label: 'Italiano' },
  { value: 'pt', label: 'Português' },
  { value: 'nl', label: 'Nederlands' },
  { value: 'hi', label: 'हिन्दी' },
]
