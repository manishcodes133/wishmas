import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect } from 'react'
import { stompSocket } from '@/services/stompSocket'
import * as api from './api'
import type { PreferencesUpdate } from './types'

export const notificationKeys = {
  all: ['notifications'] as const,
  list: (unreadOnly: boolean, page: number) => ['notifications', 'list', unreadOnly, page] as const,
  unread: ['notifications', 'unread'] as const,
  preferences: ['notifications', 'preferences'] as const,
}

/**
 * Unread count for the bell. Live while the app is open (pushed over the shared STOMP connection),
 * with a slow poll as a fallback when the socket is unavailable.
 */
export function useUnreadNotifications(enabled: boolean) {
  const client = useQueryClient()
  useEffect(() => {
    if (!enabled) return
    return stompSocket.subscribe('/user/queue/notifications', () => {
      void client.invalidateQueries({ queryKey: notificationKeys.all })
    })
  }, [client, enabled])
  return useQuery({ queryKey: notificationKeys.unread, queryFn: api.getUnreadCount, enabled, refetchInterval: 120_000, retry: false })
}

export function useNotifications(unreadOnly: boolean, page: number, size = 20) {
  return useQuery({
    queryKey: [...notificationKeys.list(unreadOnly, page), size],
    queryFn: () => api.listNotifications(unreadOnly, page, size),
    placeholderData: keepPreviousData,
    retry: false,
  })
}

export function useMarkRead() {
  const client = useQueryClient()
  return useMutation({ mutationFn: api.markRead, onSuccess: () => client.invalidateQueries({ queryKey: notificationKeys.all }) })
}

export function useMarkAllRead() {
  const client = useQueryClient()
  return useMutation({ mutationFn: api.markAllRead, onSuccess: () => client.invalidateQueries({ queryKey: notificationKeys.all }) })
}

export function useNotificationPreferences() {
  return useQuery({ queryKey: notificationKeys.preferences, queryFn: api.getPreferences, retry: false })
}

export function useUpdatePreferences() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: (input: PreferencesUpdate) => api.updatePreferences(input),
    onSuccess: (data) => client.setQueryData(notificationKeys.preferences, data),
  })
}
