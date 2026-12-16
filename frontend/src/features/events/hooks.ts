import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import * as api from './api'
import type { EventListParams } from './api'
import type { EventInput, WishmasEvent } from './types'

export const eventKeys = {
  all: ['events'] as const,
  list: (organizationId: string) => ['events', 'list', organizationId] as const,
  page: (organizationId: string, params: EventListParams) => ['events', 'list', organizationId, params] as const,
  detail: (eventId: string) => ['events', 'detail', eventId] as const,
  dashboard: (eventId: string) => ['events', 'dashboard', eventId] as const,
}

export function useEvents(organizationId: string | undefined, params: EventListParams) {
  return useQuery({
    queryKey: eventKeys.page(organizationId ?? '', params),
    queryFn: () => api.listEvents(organizationId!, params),
    enabled: !!organizationId,
    placeholderData: keepPreviousData,
    retry: false,
  })
}

export function useEvent(eventId: string | undefined) {
  return useQuery({ queryKey: eventKeys.detail(eventId ?? ''), queryFn: () => api.getEvent(eventId!), enabled: !!eventId, retry: false })
}

export function useEventDashboard(eventId: string | undefined) {
  return useQuery({ queryKey: eventKeys.dashboard(eventId ?? ''), queryFn: () => api.getEventDashboard(eventId!), enabled: !!eventId, retry: false })
}

/** After any change the server's answer is the new truth: store it and refresh lists and dashboard. */
function useEventChanged() {
  const client = useQueryClient()
  return async (event: WishmasEvent) => {
    client.setQueryData(eventKeys.detail(event.id), event)
    await Promise.all([
      client.invalidateQueries({ queryKey: eventKeys.list(event.organizationId) }),
      client.invalidateQueries({ queryKey: eventKeys.dashboard(event.id) }),
    ])
  }
}

export function useCreateEvent(organizationId: string) {
  const changed = useEventChanged()
  return useMutation({ mutationFn: (input: EventInput) => api.createEvent(organizationId, input), onSuccess: changed })
}

export function useUpdateEvent(eventId: string) {
  const changed = useEventChanged()
  return useMutation({ mutationFn: (input: EventInput) => api.updateEvent(eventId, input), onSuccess: changed })
}

export function usePublishEvent(eventId: string) {
  const changed = useEventChanged()
  return useMutation({ mutationFn: () => api.publishEvent(eventId), onSuccess: changed })
}

export function useOpenRegistration(eventId: string) {
  const changed = useEventChanged()
  return useMutation({ mutationFn: (override: boolean) => api.openRegistration(eventId, override), onSuccess: changed })
}

export function useCloseRegistration(eventId: string) {
  const changed = useEventChanged()
  return useMutation({ mutationFn: () => api.closeRegistration(eventId), onSuccess: changed })
}

export function useCancelEvent(eventId: string) {
  const changed = useEventChanged()
  return useMutation({ mutationFn: (reason: string) => api.cancelEvent(eventId, reason), onSuccess: changed })
}
