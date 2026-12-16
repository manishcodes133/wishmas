import { apiClient } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type { AppNotification, NotificationPreferences, PreferencesUpdate } from './types'

const base = '/api/v1/notifications'

export const listNotifications = async (unreadOnly: boolean, page: number, size = 20) =>
  (await apiClient.get<PageResponse<AppNotification>>(base, { params: { unreadOnly, page, size } })).data
export const getUnreadCount = async () => (await apiClient.get<{ count: number }>(`${base}/unread-count`)).data.count
export const markRead = async (id: string) => (await apiClient.post<AppNotification>(`${base}/${id}/read`)).data
export const markAllRead = async () => {
  await apiClient.post(`${base}/read-all`)
}
export const getPreferences = async () => (await apiClient.get<NotificationPreferences>(`${base}/preferences`)).data
export const updatePreferences = async (input: PreferencesUpdate) => (await apiClient.put<NotificationPreferences>(`${base}/preferences`, input)).data
