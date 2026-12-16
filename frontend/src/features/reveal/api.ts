import { apiClient } from '@/services/apiClient'
import type { RevealView, UpdateRevealSettings } from './types'

const base = (eventId: string) => `/api/v1/events/${eventId}/reveal`

export async function getReveal(eventId: string): Promise<RevealView> {
  const { data } = await apiClient.get<RevealView>(base(eventId))
  return data
}

export async function submitGuess(eventId: string, guessedUserId: string): Promise<RevealView> {
  const { data } = await apiClient.post<RevealView>(`${base(eventId)}/guesses`, { guessedUserId })
  return data
}

export async function updateRevealSettings(eventId: string, input: UpdateRevealSettings): Promise<RevealView> {
  const { data } = await apiClient.put<RevealView>(`${base(eventId)}/settings`, input)
  return data
}

export async function revealNow(eventId: string): Promise<RevealView> {
  const { data } = await apiClient.post<RevealView>(base(eventId))
  return data
}
