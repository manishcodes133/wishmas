import type { EventStatus } from '@/features/events/types'
import type { RecipientWishlist } from '@/features/wishlists/types'

export interface Exclusion {
  id: string
  giverUserId: string
  giverName: string
  receiverUserId: string
  receiverName: string
  mutual: boolean
  reason: string | null
  createdAt: string
}

export interface MatchingConfiguration {
  preventReciprocalPairs: boolean
  useHistoricalExclusions: boolean
  exclusions: Exclusion[]
  editable: boolean
}

export interface ReadinessIssue {
  code: string
  message: string
  blocking: boolean
}

export interface Readiness {
  ready: boolean
  eligibleParticipants: number
  minimumParticipants: number
  pendingApprovals: number
  exclusions: number
  issues: ReadinessIssue[]
  /** Only set by a validation (dry run). */
  feasible: boolean | null
}

export interface MatchingAuditEntry {
  action: string
  actor: string
  details: string | null
  runNumber: number | null
  at: string
}

/** Organizer fields (readiness, audit, counts) are null/empty for everyone else. Never contains pairs. */
export interface MatchingStatus {
  eventStatus: EventStatus
  matched: boolean
  matchedAt: string | null
  participantCount: number | null
  runNumber: number | null
  canExecute: boolean
  canRematch: boolean
  readiness: Readiness | null
  audit: MatchingAuditEntry[]
}

export interface MyAssignment {
  matched: boolean
  participating: boolean
  recipientName: string | null
  recipientWishlist: RecipientWishlist | null
  assignedAt: string | null
  reassigned: boolean
}

export interface ExclusionInput {
  giverUserId: string
  receiverUserId: string
  mutual: boolean
  reason?: string
}
