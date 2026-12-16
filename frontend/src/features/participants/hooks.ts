import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { eventKeys } from '@/features/events/hooks'
import * as api from './api'
import type { ParticipantListParams } from './api'

export const participantKeys = {
  all: ['participants'] as const,
  event: (eventId: string) => ['participants', eventId] as const,
  me: (eventId: string) => ['participants', eventId, 'me'] as const,
  summary: (eventId: string) => ['participants', eventId, 'summary'] as const,
  list: (eventId: string, params: ParticipantListParams) => ['participants', eventId, 'list', params] as const,
  link: (eventId: string) => ['participants', eventId, 'link'] as const,
  mine: (scope: string, page: number) => ['participants', 'mine', scope, page] as const,
}

export function useMyParticipation(eventId: string | undefined) {
  return useQuery({ queryKey: participantKeys.me(eventId ?? ''), queryFn: () => api.getMyParticipation(eventId!), enabled: !!eventId, retry: false })
}

export function useParticipantSummary(eventId: string | undefined) {
  return useQuery({ queryKey: participantKeys.summary(eventId ?? ''), queryFn: () => api.getParticipantSummary(eventId!), enabled: !!eventId, retry: false })
}

export function useParticipants(eventId: string, params: ParticipantListParams, enabled = true) {
  return useQuery({
    queryKey: participantKeys.list(eventId, params),
    queryFn: () => api.listParticipants(eventId, params),
    enabled: !!eventId && enabled,
    placeholderData: keepPreviousData,
    retry: false,
  })
}

export function useJoinLinkStatus(eventId: string, enabled: boolean) {
  return useQuery({ queryKey: participantKeys.link(eventId), queryFn: () => api.getJoinLink(eventId), enabled, retry: false })
}

export function useMyEvents(scope: 'active' | 'all', page: number) {
  return useQuery({ queryKey: participantKeys.mine(scope, page), queryFn: () => api.listMyEvents(scope, page, 12), placeholderData: keepPreviousData, retry: false })
}

/** Any participation change affects the event (count), its dashboard and every participant view. */
function useRefreshEvent(eventId: string) {
  const client = useQueryClient()
  return () =>
    Promise.all([
      client.invalidateQueries({ queryKey: participantKeys.event(eventId) }),
      client.invalidateQueries({ queryKey: ['participants', 'mine'] }),
      client.invalidateQueries({ queryKey: eventKeys.detail(eventId) }),
      client.invalidateQueries({ queryKey: eventKeys.dashboard(eventId) }),
      client.invalidateQueries({ queryKey: ['events', 'list'] }),
    ])
}

export function useJoinEvent(eventId: string) {
  const refresh = useRefreshEvent(eventId)
  return useMutation({ mutationFn: (linkToken?: string) => api.joinEvent(eventId, linkToken), onSuccess: refresh })
}

export function useLeaveEvent(eventId: string) {
  const refresh = useRefreshEvent(eventId)
  return useMutation({ mutationFn: () => api.leaveEvent(eventId), onSuccess: refresh })
}

export function useCompleteOnboarding(eventId: string) {
  const refresh = useRefreshEvent(eventId)
  return useMutation({ mutationFn: () => api.completeOnboarding(eventId), onSuccess: refresh })
}

export function useDecideParticipant(eventId: string) {
  const refresh = useRefreshEvent(eventId)
  return useMutation({
    mutationFn: ({ participantId, action, reason }: { participantId: string; action: 'approve' | 'reject' | 'remove'; reason?: string }) =>
      api.decideParticipant(eventId, participantId, action, reason),
    onSuccess: refresh,
  })
}

export function useAddParticipant(eventId: string) {
  const refresh = useRefreshEvent(eventId)
  return useMutation({ mutationFn: (userId: string) => api.addParticipant(eventId, userId), onSuccess: refresh })
}

export function useCreateJoinLink(eventId: string) {
  const client = useQueryClient()
  return useMutation({ mutationFn: () => api.createJoinLink(eventId), onSuccess: () => client.invalidateQueries({ queryKey: participantKeys.link(eventId) }) })
}

export function useDisableJoinLink(eventId: string) {
  const client = useQueryClient()
  return useMutation({ mutationFn: () => api.disableJoinLink(eventId), onSuccess: () => client.invalidateQueries({ queryKey: participantKeys.link(eventId) }) })
}
