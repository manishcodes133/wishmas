export type CardStatus = 'SCHEDULED' | 'DELIVERED' | 'CANCELLED'

export interface CardPerson {
  userId: string
  displayName: string
  hasAvatar: boolean
}

export interface CardSettings {
  enabled: boolean
  allowAnonymous: boolean
  canSend: boolean
  readOnlyReason?: string | null
  templates: { key: string; label: string }[]
}

export interface ReceivedCard {
  id: string
  template: string
  message: string
  anonymous: boolean
  /** Absent for anonymous cards. */
  from?: CardPerson | null
  deliveredAt: string
  read: boolean
}

export interface SentCard {
  id: string
  to: CardPerson
  template: string
  message: string
  anonymous: boolean
  status: CardStatus
  deliverAt: string
  deliveredAt?: string | null
  createdAt: string
}

export interface SendCardInput {
  recipientUserId: string
  template: string
  message: string
  anonymous: boolean
  deliverAt: string | null
}
