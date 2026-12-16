import { apiClient } from '@/services/apiClient'
import type { ExclusionInput, MatchingConfiguration, MatchingStatus, MyAssignment, Readiness } from './types'

const base = (eventId: string) => `/api/v1/events/${eventId}/matching`

export const getConfiguration = async (eventId: string) => (await apiClient.get<MatchingConfiguration>(`${base(eventId)}/configuration`)).data
export const updateConfiguration = async (eventId: string, input: { preventReciprocalPairs: boolean; useHistoricalExclusions: boolean }) =>
  (await apiClient.put<MatchingConfiguration>(`${base(eventId)}/configuration`, input)).data
export const addExclusion = async (eventId: string, input: ExclusionInput) =>
  (await apiClient.post<MatchingConfiguration>(`${base(eventId)}/exclusions`, input)).data
export const removeExclusion = async (eventId: string, exclusionId: string) =>
  (await apiClient.delete<MatchingConfiguration>(`${base(eventId)}/exclusions/${exclusionId}`)).data
export const validateMatching = async (eventId: string) => (await apiClient.post<Readiness>(`${base(eventId)}/validate`)).data
export const executeMatching = async (eventId: string, input: { confirm: boolean; rematch: boolean; reason?: string }) =>
  (await apiClient.post<MatchingStatus>(`${base(eventId)}/execute`, input)).data
export const getMatchingStatus = async (eventId: string) => (await apiClient.get<MatchingStatus>(`${base(eventId)}/status`)).data
export const getMyAssignment = async (eventId: string) => (await apiClient.get<MyAssignment>(`${base(eventId)}/me`)).data
