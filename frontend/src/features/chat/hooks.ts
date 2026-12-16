import { useInfiniteQuery, useMutation, useQuery, useQueryClient, type InfiniteData, type QueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { stompSocket, type SocketState } from '@/services/stompSocket'
import * as api from './api'
import type { ChatEvent, ChatMessage, Conversation, MessagePage, ReportReason } from './types'

export const chatKeys = {
  list: (eventId: string) => ['chat', 'list', eventId] as const,
  messages: (conversationId: string) => ['chat', 'messages', conversationId] as const,
}

export function useConversations(eventId: string, enabled = true) {
  return useQuery({ queryKey: chatKeys.list(eventId), queryFn: () => api.listConversations(eventId), enabled, retry: false })
}

/** Pages are newest first; each page's messages are in ascending order. */
export function useMessages(conversationId: string | null) {
  return useInfiniteQuery({
    queryKey: chatKeys.messages(conversationId ?? ''),
    queryFn: ({ pageParam }) => api.getMessages(conversationId!, pageParam),
    initialPageParam: undefined as number | undefined,
    getNextPageParam: (last: MessagePage) => (last.hasMore ? last.messages[0]?.seq : undefined),
    enabled: !!conversationId,
    retry: false,
    gcTime: 5 * 60_000,
  })
}

/** Inserts a message into the cached history unless it is already there. */
export function addMessageToCache(client: QueryClient, conversationId: string, message: ChatMessage) {
  client.setQueryData<InfiniteData<MessagePage, number | undefined>>(chatKeys.messages(conversationId), (data) => {
    if (!data) return data
    if (data.pages.some((p) => p.messages.some((m) => m.id === message.id))) return data
    const [newest, ...rest] = data.pages
    const messages = [...(newest?.messages ?? []), message].sort((a, b) => a.seq - b.seq)
    return { ...data, pages: [{ hasMore: newest?.hasMore ?? false, messages }, ...rest] }
  })
}

function updateConversation(client: QueryClient, eventId: string, conversationId: string, update: (c: Conversation) => Conversation) {
  client.setQueryData<Conversation[]>(chatKeys.list(eventId), (list) => list?.map((c) => (c.id === conversationId ? update(c) : c)))
}

/**
 * Live updates for chat: applies pushed events to the cache, and refetches everything after a
 * reconnect so nothing missed while offline is lost. Returns the connection state.
 */
export function useChatSocket(): SocketState {
  const client = useQueryClient()
  const [state, setState] = useState<SocketState>(stompSocket.getState())

  useEffect(() => {
    let wasConnected = false
    const offState = stompSocket.onState((next) => {
      setState(next)
      if (next === 'connected') {
        if (wasConnected) void client.invalidateQueries({ queryKey: ['chat'] })
        wasConnected = true
      }
    })
    const offEvents = stompSocket.subscribe('/user/queue/chat', (raw) => {
      const event = raw as ChatEvent
      if (!event || typeof event !== 'object' || !('conversationId' in event)) return
      if (event.type === 'MESSAGE') {
        addMessageToCache(client, event.conversationId, event.message)
        updateConversation(client, event.eventId, event.conversationId, (c) => ({
          ...c,
          lastSeq: Math.max(c.lastSeq, event.message.seq),
          unread: event.message.mine ? c.unread : c.unread + 1,
          myLastReadSeq: event.message.mine ? Math.max(c.myLastReadSeq, event.message.seq) : c.myLastReadSeq,
          lastMessagePreview: event.message.body.slice(0, 80),
          lastMessageAt: event.message.createdAt,
        }))
      } else if (event.type === 'READ') {
        updateConversation(client, event.eventId, event.conversationId, (c) => ({ ...c, otherLastReadSeq: Math.max(c.otherLastReadSeq, event.readUpToSeq) }))
      } else {
        void client.invalidateQueries({ queryKey: chatKeys.list(event.eventId) })
      }
    })
    return () => {
      offEvents()
      offState()
    }
  }, [client])

  return state
}

export function useSendMessage(eventId: string, conversationId: string) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: ({ clientMessageId, body }: { clientMessageId: string; body: string }) => api.sendMessage(conversationId, clientMessageId, body),
    onSuccess: (message) => {
      addMessageToCache(client, conversationId, message)
      updateConversation(client, eventId, conversationId, (c) => ({
        ...c,
        lastSeq: Math.max(c.lastSeq, message.seq),
        myLastReadSeq: Math.max(c.myLastReadSeq, message.seq),
        lastMessagePreview: message.body.slice(0, 80),
        lastMessageAt: message.createdAt,
      }))
    },
  })
}

export function useMarkRead(eventId: string) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: ({ conversationId, upToSeq }: { conversationId: string; upToSeq: number }) => api.markRead(conversationId, upToSeq),
    onSuccess: (conversation) => updateConversation(client, eventId, conversation.id, () => conversation),
  })
}

export function useSetBlocked(eventId: string) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: ({ conversationId, blocked }: { conversationId: string; blocked: boolean }) => api.setBlocked(conversationId, blocked),
    onSuccess: (conversation) => updateConversation(client, eventId, conversation.id, () => conversation),
  })
}

export function useReportMessage(conversationId: string) {
  return useMutation({
    mutationFn: ({ messageId, reason, details }: { messageId: string; reason: ReportReason; details?: string }) =>
      api.reportMessage(conversationId, messageId, reason, details),
  })
}
