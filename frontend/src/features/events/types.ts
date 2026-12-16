/** Shapes shared with backend/src/main/java/com/wishmas/events. */

export type EventType = 'SECRET_SANTA' | 'GIFT_EXCHANGE' | 'CHRISTMAS_CELEBRATION' | 'CUSTOM'
export type EventStatus =
  | 'DRAFT'
  | 'UPCOMING'
  | 'REGISTRATION_OPEN'
  | 'REGISTRATION_CLOSED'
  | 'MATCHING'
  | 'ACTIVE'
  | 'REVEAL_PENDING'
  | 'COMPLETED'
  | 'CANCELLED'
export type EventStatusFilter = EventStatus | 'ALL'
export type EventTypeFilter = EventType | 'ALL'
export type EventSort = 'created' | 'name' | 'giftExchange' | 'registrationOpens'

export interface EventPermissions {
  isOrganizer: boolean
  canEdit: boolean
  canPublish: boolean
  canOpenRegistration: boolean
  canCloseRegistration: boolean
  canCancel: boolean
}

/** Local date-times as typed in the event's own time zone (`2026-12-24T18:30:00`). */
export interface LocalSchedule {
  registrationOpensAt: string | null
  registrationClosesAt: string | null
  matchingScheduledAt: string | null
  giftPurchaseDeadline: string | null
  giftExchangeAt: string | null
  revealScheduledAt: string | null
}

export interface WishmasEvent {
  id: string
  organizationId: string
  organizationName: string
  name: string
  slug: string
  description: string | null
  eventType: EventType
  coverImageUrl: string | null
  customMessage: string | null
  timeZone: string
  status: EventStatus
  budget: { hasBudgetLimit: boolean; minimumBudget: number | null; maximumBudget: number | null; currency: string | null }
  registration: {
    opensAt: string | null
    closesAt: string | null
    participantLimit: number | null
    minimumParticipants: number
    allowSelfRegistration: boolean
    requireOrganizerApproval: boolean
    allowLateRegistration: boolean
    allowMemberWithdrawal: boolean
  }
  schedule: { matchingScheduledAt: string | null; giftPurchaseDeadline: string | null; giftExchangeAt: string | null; revealScheduledAt: string | null }
  localTimes: LocalSchedule
  participation: {
    requireWishlist: boolean
    allowAnonymousChat: boolean
    allowWishlistUpdatesAfterMatching: boolean
    wallEnabled: boolean
    allowAnonymousWallPosts: boolean
  }
  /** Null until participant registration exists (a later phase). Never estimated. */
  participantCount: number | null
  createdBy: string
  publishedAt: string | null
  cancelledAt: string | null
  cancellationReason: string | null
  createdAt: string
  updatedAt: string
  permissions: EventPermissions
}

export interface EventSummary {
  id: string
  name: string
  slug: string
  eventType: EventType
  status: EventStatus
  coverImageUrl: string | null
  timeZone: string
  registrationOpensAt: string | null
  registrationClosesAt: string | null
  giftExchangeAt: string | null
  participantCount: number | null
  participantLimit: number | null
  createdAt: string
}

export interface EventInput {
  name: string
  description: string | null
  eventType: EventType
  coverImageUrl: string | null
  customMessage: string | null
  timeZone: string
  hasBudgetLimit: boolean
  minimumBudget: number | null
  maximumBudget: number | null
  currency: string | null
  registrationOpensAt: string | null
  registrationClosesAt: string | null
  participantLimit: number | null
  minimumParticipants: number
  allowSelfRegistration: boolean
  requireOrganizerApproval: boolean
  allowLateRegistration: boolean
  allowMemberWithdrawal: boolean
  matchingScheduledAt: string | null
  giftPurchaseDeadline: string | null
  giftExchangeAt: string | null
  revealScheduledAt: string | null
  requireWishlist: boolean
  allowAnonymousChat: boolean
  allowWishlistUpdatesAfterMatching: boolean
  wallEnabled: boolean
  allowAnonymousWallPosts: boolean
  publish?: boolean
}

export type RegistrationPhase = 'NOT_SCHEDULED' | 'NOT_YET_OPEN' | 'OPEN' | 'CLOSED'

export interface EventDashboard {
  event: WishmasEvent
  progressStep: number
  progressSteps: number
  registrationPhase: RegistrationPhase
  milestones: { key: string; label: string; at: string; passed: boolean }[]
  attention: string[]
  publishIssues: { field: string; message: string }[]
  history: { from: EventStatus | null; to: EventStatus; actor: string; reason: string | null; overrideUsed: boolean; at: string }[]
}
