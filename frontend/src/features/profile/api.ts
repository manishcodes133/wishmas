import { apiClient } from '@/services/apiClient'
import type { Profile, ProfileInput } from './types'

export async function fetchMyProfile(): Promise<Profile> {
  const { data } = await apiClient.get<Profile>('/api/v1/users/me/profile')
  return data
}

export async function updateMyProfile(input: ProfileInput): Promise<Profile> {
  const { data } = await apiClient.put<Profile>('/api/v1/users/me/profile', input)
  return data
}

/** Another member's picture (allowed only for people who share an organization). Needs the bearer token, so a blob. */
export async function fetchUserAvatarBlob(userId: string): Promise<Blob> {
  const { data } = await apiClient.get<Blob>(`/api/v1/users/${userId}/avatar`, { responseType: 'blob' })
  return data
}
