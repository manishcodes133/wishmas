import type { EventStatus, EventType } from '@/features/events/types'

/** Shapes shared with backend/src/main/java/com/wishmas/participants. */

export type ParticipantStatus = 'PENDING_APPROVAL' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN' | 'REMOVED'
export type ParticipantSource = 'SELF' | 'LINK' | 'ORGANIZER'

export interface Participant {
  id: string
  userId: string
  name: string
  status: ParticipantStatus
  source: ParticipantSource
  registeredAt: string
  approvedAt: string | null
  rejectedAt: string | null
  withdrawnAt: string | null
  removedAt: string | null
  decisionReason: string | null
  onboardingComplete: boolean
}

export interface Eligibility {
  canJoin: boolean
  reason: string | null
  requiresApproval: boolean
  linkRequired: boolean
  spotsAvailable: boolean
}

export interface MyParticipation {
  participant: Participant | null
  eligibility: Eligibility
  canLeave: boolean
  canCompleteOnboarding: boolean
}

export interface ParticipantSummary {
  approved: number
  /** Organizers only. */
  pending: number | null
  rejected: number | null
  withdrawn: number | null
  removed: number | null
  onboardingIncomplete: number | null
  participantLimit: number | null
  minimumParticipants: number
  minimumReached: boolean
  spotsLeft: number | null
}

export interface JoinLinkStatus {
  enabled: boolean
  createdAt: string | null
}

export interface MyEvent {
  eventId: string
  eventName: string
  eventType: EventType
  eventStatus: EventStatus
  coverImageUrl: string | null
  timeZone: string
  organizationId: string
  organizationName: string
  giftExchangeAt: string | null
  participantStatus: ParticipantStatus
  onboardingComplete: boolean
  registeredAt: string
}
