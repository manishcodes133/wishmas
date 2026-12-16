import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { eventKeys } from '@/features/events/hooks'
import * as api from './api'
import type { ExclusionInput, MatchingConfiguration } from './types'

export const matchingKeys = {
  event: (eventId: string) => ['matching', eventId] as const,
  configuration: (eventId: string) => ['matching', eventId, 'configuration'] as const,
  status: (eventId: string) => ['matching', eventId, 'status'] as const,
  me: (eventId: string) => ['matching', eventId, 'me'] as const,
}

export function useMatchingStatus(eventId: string | undefined) {
  return useQuery({ queryKey: matchingKeys.status(eventId ?? ''), queryFn: () => api.getMatchingStatus(eventId!), enabled: !!eventId, retry: false })
}

export function useMatchingConfiguration(eventId: string) {
  return useQuery({ queryKey: matchingKeys.configuration(eventId), queryFn: () => api.getConfiguration(eventId), retry: false })
}

/** The assignment is sensitive: fetched only when asked for and dropped from the cache as soon as it is unused. */
export function useMyAssignment(eventId: string, enabled: boolean) {
  return useQuery({ queryKey: matchingKeys.me(eventId), queryFn: () => api.getMyAssignment(eventId), enabled, retry: false, gcTime: 0, staleTime: 0 })
}

function useConfigurationMutation<TVars>(eventId: string, fn: (vars: TVars) => Promise<MatchingConfiguration>) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: fn,
    onSuccess: (config) => {
      client.setQueryData(matchingKeys.configuration(eventId), config)
      void client.invalidateQueries({ queryKey: matchingKeys.status(eventId) })
    },
  })
}

export function useUpdateMatchingConfiguration(eventId: string) {
  return useConfigurationMutation(eventId, (input: { preventReciprocalPairs: boolean; useHistoricalExclusions: boolean }) => api.updateConfiguration(eventId, input))
}

export function useAddExclusion(eventId: string) {
  return useConfigurationMutation(eventId, (input: ExclusionInput) => api.addExclusion(eventId, input))
}

export function useRemoveExclusion(eventId: string) {
  return useConfigurationMutation(eventId, (exclusionId: string) => api.removeExclusion(eventId, exclusionId))
}

export function useValidateMatching(eventId: string) {
  return useMutation({ mutationFn: () => api.validateMatching(eventId) })
}

export function useExecuteMatching(eventId: string) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: (input: { rematch: boolean; reason?: string }) => api.executeMatching(eventId, { confirm: true, ...input }),
    onSuccess: (status) => {
      client.setQueryData(matchingKeys.status(eventId), status)
      void client.invalidateQueries({ queryKey: matchingKeys.event(eventId) })
      void client.invalidateQueries({ queryKey: eventKeys.detail(eventId) })
      void client.invalidateQueries({ queryKey: eventKeys.dashboard(eventId) })
    },
  })
}
