import { apiClient } from '@/services/apiClient'
import type { GiftInput, GiftProgress, GiftStatus, IncomingGift, MyGift } from './types'

const base = (eventId: string) => `/api/v1/events/${eventId}/gifts`

export const getMyGift = async (eventId: string) => (await apiClient.get<MyGift>(`${base(eventId)}/mine`)).data
export const saveMyGift = async (eventId: string, input: GiftInput) => (await apiClient.put<MyGift>(`${base(eventId)}/mine`, input)).data
export const setGiftStatus = async (eventId: string, status: GiftStatus) => (await apiClient.put<MyGift>(`${base(eventId)}/mine/status`, { status })).data
export const getIncomingGift = async (eventId: string) => (await apiClient.get<IncomingGift>(`${base(eventId)}/incoming`)).data
export const confirmReceived = async (eventId: string) => (await apiClient.post<IncomingGift>(`${base(eventId)}/incoming/received`)).data
export const getGiftProgress = async (eventId: string) => (await apiClient.get<GiftProgress>(`${base(eventId)}/progress`)).data
