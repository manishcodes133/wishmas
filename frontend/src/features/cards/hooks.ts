import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import * as api from './api'
import type { SendCardInput } from './types'

export const cardKeys = {
  all: (eventId: string) => ['cards', eventId] as const,
  settings: (eventId: string) => ['cards', eventId, 'settings'] as const,
  recipients: (eventId: string) => ['cards', eventId, 'recipients'] as const,
  received: (eventId: string) => ['cards', eventId, 'received'] as const,
  sent: (eventId: string) => ['cards', eventId, 'sent'] as const,
}

export function useCardSettings(eventId: string) {
  return useQuery({ queryKey: cardKeys.settings(eventId), queryFn: () => api.getCardSettings(eventId), retry: false })
}

export function useRecipients(eventId: string, enabled: boolean) {
  return useQuery({ queryKey: cardKeys.recipients(eventId), queryFn: () => api.getRecipients(eventId), enabled, retry: false })
}

export function useReceivedCards(eventId: string, enabled: boolean) {
  return useQuery({ queryKey: cardKeys.received(eventId), queryFn: () => api.getReceived(eventId), enabled, retry: false })
}

export function useSentCards(eventId: string, enabled: boolean) {
  return useQuery({ queryKey: cardKeys.sent(eventId), queryFn: () => api.getSent(eventId), enabled, retry: false })
}

function useCardMutation<TVars, TData>(eventId: string, fn: (vars: TVars) => Promise<TData>) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: fn,
    onSuccess: () => {
      void client.invalidateQueries({ queryKey: cardKeys.all(eventId) })
      // Unread-card counts on the games dashboard.
      void client.invalidateQueries({ queryKey: ['games', eventId, 'activities'] })
    },
  })
}

export function useSendCard(eventId: string) {
  return useCardMutation(eventId, (input: SendCardInput) => api.sendCard(eventId, input))
}

export function useMarkCardRead(eventId: string) {
  return useCardMutation(eventId, (cardId: string) => api.markCardRead(eventId, cardId))
}

export function useRemoveCard(eventId: string) {
  return useCardMutation(eventId, (cardId: string) => api.removeCard(eventId, cardId))
}
