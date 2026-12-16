import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import * as api from './api'
import type { RevealView, UpdateRevealSettings } from './types'

export const revealKeys = {
  view: (eventId: string) => ['reveal', eventId] as const,
}

/**
 * The reveal state. While the reveal is near it is re-read more often, so the page flips to the
 * revealed state soon after the server reveals (the server, not this timer, decides when).
 */
export function useReveal(eventId: string) {
  return useQuery({
    queryKey: revealKeys.view(eventId),
    queryFn: () => api.getReveal(eventId),
    retry: false,
    refetchInterval: (query) => {
      const data = query.state.data
      if (!data || data.phase === 'REVEALED' || data.phase === 'NOT_READY') return false
      const due = data.revealAt ? new Date(data.revealAt).getTime() - Date.now() : Infinity
      return due < 2 * 60_000 ? 15_000 : 120_000
    },
  })
}

function useRevealMutation<TVars>(eventId: string, fn: (vars: TVars) => Promise<RevealView>) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: fn,
    onSuccess: (data) => {
      client.setQueryData(revealKeys.view(eventId), data)
      // Status, chat and gift screens depend on the event's stage.
      void client.invalidateQueries({ queryKey: ['events'] })
      void client.invalidateQueries({ queryKey: ['chat'] })
      void client.invalidateQueries({ queryKey: ['gifts'] })
    },
  })
}

export function useSubmitGuess(eventId: string) {
  return useRevealMutation(eventId, (guessedUserId: string) => api.submitGuess(eventId, guessedUserId))
}

export function useUpdateRevealSettings(eventId: string) {
  return useRevealMutation(eventId, (input: UpdateRevealSettings) => api.updateRevealSettings(eventId, input))
}

export function useRevealNow(eventId: string) {
  return useRevealMutation(eventId, () => api.revealNow(eventId))
}
