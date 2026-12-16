import { apiClient } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type { EventDashboard, EventInput, EventSort, EventStatusFilter, EventSummary, EventTypeFilter, WishmasEvent } from './types'

const orgBase = (organizationId: string) => `/api/v1/organizations/${organizationId}/events`
const eventBase = (eventId: string) => `/api/v1/events/${eventId}`

export interface EventListParams {
  status: EventStatusFilter
  type: EventTypeFilter
  search: string
  sort: EventSort
  order: 'asc' | 'desc'
  page: number
  size: number
}

export async function createEvent(organizationId: string, input: EventInput): Promise<WishmasEvent> {
  const { data } = await apiClient.post<WishmasEvent>(orgBase(organizationId), input)
  return data
}

export async function listEvents(organizationId: string, params: EventListParams): Promise<PageResponse<EventSummary>> {
  const { data } = await apiClient.get<PageResponse<EventSummary>>(orgBase(organizationId), { params })
  return data
}

export async function getEvent(eventId: string): Promise<WishmasEvent> {
  const { data } = await apiClient.get<WishmasEvent>(eventBase(eventId))
  return data
}

export async function updateEvent(eventId: string, input: EventInput): Promise<WishmasEvent> {
  const { data } = await apiClient.put<WishmasEvent>(eventBase(eventId), input)
  return data
}

export async function getEventDashboard(eventId: string): Promise<EventDashboard> {
  const { data } = await apiClient.get<EventDashboard>(`${eventBase(eventId)}/dashboard`)
  return data
}

export async function publishEvent(eventId: string): Promise<WishmasEvent> {
  const { data } = await apiClient.post<WishmasEvent>(`${eventBase(eventId)}/publish`)
  return data
}

export async function openRegistration(eventId: string, override: boolean): Promise<WishmasEvent> {
  const { data } = await apiClient.post<WishmasEvent>(`${eventBase(eventId)}/registration/open`, null, { params: { override } })
  return data
}

export async function closeRegistration(eventId: string): Promise<WishmasEvent> {
  const { data } = await apiClient.post<WishmasEvent>(`${eventBase(eventId)}/registration/close`)
  return data
}

export async function cancelEvent(eventId: string, reason: string): Promise<WishmasEvent> {
  const { data } = await apiClient.post<WishmasEvent>(`${eventBase(eventId)}/cancel`, { reason })
  return data
}
