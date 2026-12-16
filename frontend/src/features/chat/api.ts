import { apiClient } from '@/services/apiClient'
import type { ChatMessage, Conversation, MessagePage, ReportReason } from './types'

const chat = (conversationId: string) => `/api/v1/chats/${conversationId}`

export const listConversations = async (eventId: string) => (await apiClient.get<Conversation[]>(`/api/v1/events/${eventId}/chats`)).data
export const getMessages = async (conversationId: string, before?: number) =>
  (await apiClient.get<MessagePage>(`${chat(conversationId)}/messages`, { params: { before, size: 30 } })).data
export const sendMessage = async (conversationId: string, clientMessageId: string, body: string) =>
  (await apiClient.post<ChatMessage>(`${chat(conversationId)}/messages`, { clientMessageId, body })).data
export const markRead = async (conversationId: string, upToSeq: number) => (await apiClient.put<Conversation>(`${chat(conversationId)}/read`, { upToSeq })).data
export const setBlocked = async (conversationId: string, blocked: boolean) =>
  (blocked ? await apiClient.post<Conversation>(`${chat(conversationId)}/block`) : await apiClient.delete<Conversation>(`${chat(conversationId)}/block`)).data
export const reportMessage = async (conversationId: string, messageId: string, reason: ReportReason, details?: string) => {
  await apiClient.post(`${chat(conversationId)}/messages/${messageId}/report`, { reason, details })
}
