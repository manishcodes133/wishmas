import { apiClient } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type { JoinLinkStatus, MyEvent, MyParticipation, Participant, ParticipantSummary } from './types'

const base = (eventId: string) => `/api/v1/events/${eventId}/participants`

export interface ParticipantListParams {
  status: string
  search: string
  page: number
  size: number
}

export const getMyParticipation = async (eventId: string) => (await apiClient.get<MyParticipation>(`${base(eventId)}/me`)).data

/** The link token travels in the request body, never in a URL. */
export const joinEvent = async (eventId: string, linkToken?: string) =>
  (await apiClient.post<MyParticipation>(`${base(eventId)}/join`, linkToken ? { linkToken } : {})).data

export const leaveEvent = async (eventId: string) => (await apiClient.post<MyParticipation>(`${base(eventId)}/leave`)).data

export const completeOnboarding = async (eventId: string) => (await apiClient.post<MyParticipation>(`${base(eventId)}/me/onboarding`)).data

export const listParticipants = async (eventId: string, params: ParticipantListParams) =>
  (await apiClient.get<PageResponse<Participant>>(base(eventId), { params })).data

export const getParticipantSummary = async (eventId: string) => (await apiClient.get<ParticipantSummary>(`${base(eventId)}/summary`)).data

export const addParticipant = async (eventId: string, userId: string) => (await apiClient.post<Participant>(base(eventId), { userId })).data

export const decideParticipant = async (eventId: string, participantId: string, action: 'approve' | 'reject' | 'remove', reason?: string) =>
  (await apiClient.post<Participant>(`${base(eventId)}/${participantId}/${action}`, action === 'approve' ? undefined : { reason: reason || null })).data

export const getJoinLink = async (eventId: string) => (await apiClient.get<JoinLinkStatus>(`/api/v1/events/${eventId}/join-link`)).data

export const createJoinLink = async (eventId: string) =>
  (await apiClient.post<{ token: string; createdAt: string }>(`/api/v1/events/${eventId}/join-link`)).data

export const disableJoinLink = async (eventId: string) => {
  await apiClient.delete(`/api/v1/events/${eventId}/join-link`)
}

export const listMyEvents = async (scope: 'active' | 'all', page: number, size: number) =>
  (await apiClient.get<PageResponse<MyEvent>>('/api/v1/users/me/events', { params: { scope, page, size } })).data

/** The full join URL. The token sits in the fragment, so it is never sent to a server or leaked as a referrer. */
export const joinUrl = (eventId: string, token: string) => `${window.location.origin}/app/events/${eventId}/join#t=${encodeURIComponent(token)}`
