export type ChatRole = 'SANTA' | 'RECIPIENT'
export type ReportReason = 'HARASSMENT' | 'INAPPROPRIATE' | 'SPAM' | 'IDENTITY' | 'OTHER'

export interface ChatMessage {
  id: string
  seq: number
  senderRole: ChatRole
  mine: boolean
  body: string
  createdAt: string
  /** Only present on the caller's own messages, to match optimistic sends. */
  clientMessageId: string | null
}

export interface MessagePage {
  messages: ChatMessage[]
  hasMore: boolean
}

export interface Conversation {
  id: string
  eventId: string
  myRole: ChatRole
  /** The Santa's persona (for the recipient) or the recipient's name (for the Santa). */
  title: string
  /** Set when the caller is the Santa: how the recipient sees them. */
  myPersona: string | null
  lastSeq: number
  myLastReadSeq: number
  otherLastReadSeq: number
  unread: number
  lastMessagePreview: string | null
  lastMessageAt: string | null
  blocked: boolean
  blockedByMe: boolean
  canSend: boolean
  readOnlyReason: string | null
}

export type ChatEvent =
  | { type: 'MESSAGE'; conversationId: string; eventId: string; message: ChatMessage }
  | { type: 'READ'; conversationId: string; eventId: string; readUpToSeq: number }
  | { type: 'STATUS'; conversationId: string; eventId: string; blocked: boolean }
