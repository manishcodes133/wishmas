import { z } from 'zod'

/**
 * Client-side validation. It mirrors the backend rules for fast feedback; the backend remains the
 * authority (it also rejects common passwords) and its field errors are shown on the same fields.
 */

export const PASSWORD_MIN_LENGTH = 10
export const PASSWORD_MAX_BYTES = 72

const email = z.string().trim().min(1, 'Enter your email address').max(254, 'Email is too long').pipe(z.email('Enter a valid email address'))

const password = z
  .string()
  .min(PASSWORD_MIN_LENGTH, `Use at least ${PASSWORD_MIN_LENGTH} characters`)
  .refine((value) => new TextEncoder().encode(value).length <= PASSWORD_MAX_BYTES, 'Password is too long')
  .refine((value) => value.trim().length > 0, 'Password cannot be only spaces')

/** Rejects `<`, `>` and control characters, like the backend. */
const safeText = /^[^\p{Cc}<>]*$/u

export const registerSchema = z
  .object({
    fullName: z.string().trim().min(1, 'Enter your full name').max(100, 'Name is too long').regex(safeText, 'Name contains invalid characters'),
    email,
    password,
    confirmPassword: z.string().min(1, 'Confirm your password'),
    acceptTerms: z.boolean().refine((value) => value, 'You must accept the terms to create an account'),
  })
  .refine((data) => data.password === data.confirmPassword, { path: ['confirmPassword'], message: 'Passwords do not match' })
export type RegisterValues = z.infer<typeof registerSchema>

export const loginSchema = z.object({
  email,
  password: z.string().min(1, 'Enter your password'),
})
export type LoginValues = z.infer<typeof loginSchema>

export const emailOnlySchema = z.object({ email })
export type EmailOnlyValues = z.infer<typeof emailOnlySchema>

export const resetPasswordSchema = z
  .object({ password, confirmPassword: z.string().min(1, 'Confirm your password') })
  .refine((data) => data.password === data.confirmPassword, { path: ['confirmPassword'], message: 'Passwords do not match' })
export type ResetPasswordValues = z.infer<typeof resetPasswordSchema>

export const changePasswordSchema = z
  .object({
    currentPassword: z.string().min(1, 'Enter your current password'),
    password,
    confirmPassword: z.string().min(1, 'Confirm your new password'),
  })
  .refine((data) => data.password === data.confirmPassword, { path: ['confirmPassword'], message: 'Passwords do not match' })
  .refine((data) => data.password !== data.currentPassword, { path: ['password'], message: 'Choose a password different from your current one' })
export type ChangePasswordValues = z.infer<typeof changePasswordSchema>

export const profileSchema = z.object({
  fullName: z.string().trim().min(1, 'Enter your full name').max(100, 'Name is too long').regex(safeText, 'Name contains invalid characters'),
  displayName: z.string().trim().max(50, 'Display name is too long').regex(safeText, 'Display name contains invalid characters'),
})
export type ProfileValues = z.infer<typeof profileSchema>

export const preferencesSchema = z.object({
  timeZone: z.string().min(1, 'Choose a time zone'),
  emailNotifications: z.boolean(),
  reminderEmails: z.boolean(),
})
export type PreferencesValues = z.infer<typeof preferencesSchema>
