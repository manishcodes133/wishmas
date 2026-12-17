import { apiClient } from '@/services/apiClient'
import type { AuthSession, MessageResponse, UserPreferences, UserProfile } from './types'

/** All auth + profile HTTP calls. Components use the hooks/provider, never these directly. */

export interface RegisterInput {
  fullName: string
  email: string
  password: string
  confirmPassword: string
  acceptTerms: boolean
}

export async function register(input: RegisterInput): Promise<UserProfile> {
  const { data } = await apiClient.post<UserProfile>('/api/v1/auth/register', input)
  return data
}

export async function login(email: string, password: string): Promise<AuthSession> {
  const { data } = await apiClient.post<AuthSession>('/api/v1/auth/login', { email, password })
  return data
}

/** Exchanges a Google ID token for a Wishmas session (creates a verified account on first use). */
export async function loginWithGoogle(credential: string): Promise<AuthSession> {
  const { data } = await apiClient.post<AuthSession>('/api/v1/auth/google', { credential })
  return data
}

/** Public sign-in options. `googleClientId` is null when Sign in with Google is turned off. */
export async function fetchAuthConfig(): Promise<{ googleClientId: string | null }> {
  const { data } = await apiClient.get<{ googleClientId?: string | null }>('/api/v1/system/auth-config')
  return { googleClientId: typeof data?.googleClientId === 'string' && data.googleClientId ? data.googleClientId : null }
}

export async function logout(): Promise<void> {
  await apiClient.post('/api/v1/auth/logout')
}

export async function verifyEmail(token: string): Promise<MessageResponse> {
  const { data } = await apiClient.post<MessageResponse>('/api/v1/auth/verify-email', { token })
  return data
}

export async function resendVerification(email: string): Promise<MessageResponse> {
  const { data } = await apiClient.post<MessageResponse>('/api/v1/auth/resend-verification', { email })
  return data
}

export async function forgotPassword(email: string): Promise<MessageResponse> {
  const { data } = await apiClient.post<MessageResponse>('/api/v1/auth/forgot-password', { email })
  return data
}

export async function validateResetToken(token: string): Promise<void> {
  await apiClient.post('/api/v1/auth/reset-password/validate', { token })
}

export async function resetPassword(token: string, password: string, confirmPassword: string): Promise<MessageResponse> {
  const { data } = await apiClient.post<MessageResponse>('/api/v1/auth/reset-password', { token, password, confirmPassword })
  return data
}

export async function changePassword(currentPassword: string, password: string, confirmPassword: string): Promise<MessageResponse> {
  const { data } = await apiClient.post<MessageResponse>('/api/v1/auth/change-password', {
    currentPassword,
    password,
    confirmPassword,
  })
  return data
}

/* ---------------- Profile ---------------- */

export async function updateProfile(input: { fullName: string; displayName: string }): Promise<UserProfile> {
  const { data } = await apiClient.patch<UserProfile>('/api/v1/users/me', input)
  return data
}

export async function updatePreferences(input: UserPreferences): Promise<UserProfile> {
  const { data } = await apiClient.put<UserProfile>('/api/v1/users/me/preferences', input)
  return data
}

export async function uploadAvatar(file: File): Promise<UserProfile> {
  const form = new FormData()
  form.append('file', file)
  const { data } = await apiClient.put<UserProfile>('/api/v1/users/me/avatar', form)
  return data
}

export async function deleteAvatar(): Promise<UserProfile> {
  const { data } = await apiClient.delete<UserProfile>('/api/v1/users/me/avatar')
  return data
}

/** The picture endpoint needs the bearer token, so it is fetched as a blob rather than used as an <img src>. */
export async function fetchAvatarBlob(): Promise<Blob> {
  const { data } = await apiClient.get<Blob>('/api/v1/users/me/avatar', { responseType: 'blob' })
  return data
}

/** The signed-in account (used to refresh the app-wide user after the profile changes). */
export async function fetchMe(): Promise<UserProfile> {
  const { data } = await apiClient.get<UserProfile>('/api/v1/users/me')
  return data
}
