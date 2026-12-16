import { apiClient } from '@/services/apiClient'
import type { CardPerson, CardSettings, ReceivedCard, SendCardInput, SentCard } from './types'

const base = (eventId: string) => `/api/v1/events/${eventId}/cards`

export async function getCardSettings(eventId: string): Promise<CardSettings> {
  const { data } = await apiClient.get<CardSettings>(`${base(eventId)}/settings`)
  return data
}

export async function getRecipients(eventId: string): Promise<CardPerson[]> {
  const { data } = await apiClient.get<CardPerson[]>(`${base(eventId)}/recipients`)
  return data
}

export async function sendCard(eventId: string, input: SendCardInput): Promise<SentCard> {
  const { data } = await apiClient.post<SentCard>(base(eventId), input)
  return data
}

export async function getReceived(eventId: string): Promise<ReceivedCard[]> {
  const { data } = await apiClient.get<ReceivedCard[]>(`${base(eventId)}/received`)
  return data
}

export async function getSent(eventId: string): Promise<SentCard[]> {
  const { data } = await apiClient.get<SentCard[]>(`${base(eventId)}/sent`)
  return data
}

export async function markCardRead(eventId: string, cardId: string): Promise<void> {
  await apiClient.post(`${base(eventId)}/${cardId}/read`)
}

export async function removeCard(eventId: string, cardId: string): Promise<void> {
  await apiClient.delete(`${base(eventId)}/${cardId}`)
}
