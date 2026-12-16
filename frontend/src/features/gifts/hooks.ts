import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import * as api from './api'
import type { GiftInput, GiftStatus } from './types'

export const giftKeys = {
  mine: (eventId: string) => ['gifts', eventId, 'mine'] as const,
  incoming: (eventId: string) => ['gifts', eventId, 'incoming'] as const,
  progress: (eventId: string) => ['gifts', eventId, 'progress'] as const,
}

export function useMyGift(eventId: string) {
  return useQuery({ queryKey: giftKeys.mine(eventId), queryFn: () => api.getMyGift(eventId), retry: false, gcTime: 60_000 })
}

export function useIncomingGift(eventId: string) {
  return useQuery({ queryKey: giftKeys.incoming(eventId), queryFn: () => api.getIncomingGift(eventId), retry: false })
}

export function useGiftProgress(eventId: string, enabled: boolean) {
  return useQuery({ queryKey: giftKeys.progress(eventId), queryFn: () => api.getGiftProgress(eventId), enabled, retry: false })
}

export function useSaveGift(eventId: string) {
  const client = useQueryClient()
  return useMutation({ mutationFn: (input: GiftInput) => api.saveMyGift(eventId, input), onSuccess: (data) => client.setQueryData(giftKeys.mine(eventId), data) })
}

export function useSetGiftStatus(eventId: string) {
  const client = useQueryClient()
  return useMutation({ mutationFn: (status: GiftStatus) => api.setGiftStatus(eventId, status), onSuccess: (data) => client.setQueryData(giftKeys.mine(eventId), data) })
}

export function useConfirmReceived(eventId: string) {
  const client = useQueryClient()
  return useMutation({ mutationFn: () => api.confirmReceived(eventId), onSuccess: (data) => client.setQueryData(giftKeys.incoming(eventId), data) })
}
