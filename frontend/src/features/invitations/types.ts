/** Shapes returned by the invitation APIs. Keep in sync with the backend DTO records. */
import type { MembershipRole } from '@/features/organizations/types'

export type InvitationStatus = 'PENDING' | 'ACCEPTED' | 'DECLINED' | 'EXPIRED' | 'REVOKED'
export type DeliveryStatus = 'NOT_SENT' | 'QUEUED' | 'SENT' | 'FAILED'
export type InvitationType = 'ORGANIZATION' | 'PRIVATE_GROUP'
/** Roles an invitation can grant. Ownership can never be granted by invitation. */
export type InviteRole = Exclude<MembershipRole, 'OWNER'>
export type InvitationStatusFilter = 'ALL' | InvitationStatus

/** An invitation as an owner/admin sees it. Never contains the token. */
export interface Invitation {
  id: string
  invitedEmail: string
  role: MembershipRole
  type: InvitationType
  status: InvitationStatus
  deliveryStatus: DeliveryStatus
  invitedBy: string
  createdAt: string
  expiresAt: string
  lastSentAt?: string
  sendCount: number
  acceptedAt?: string
  declinedAt?: string
  revokedAt?: string
  canManage: boolean
}

export type InviteOutcome = 'CREATED' | 'ALREADY_MEMBER' | 'ALREADY_INVITED' | 'PENDING_LIMIT_REACHED' | 'RATE_LIMITED' | 'FAILED'

export interface InvitationResult {
  email: string
  outcome: InviteOutcome
  message?: string
  invitation?: Invitation
  /** Only for link-only invitations, only in this response. A secret. */
  inviteLink?: string
}

export interface InvitationBatch {
  results: InvitationResult[]
  created: number
  failed: number
}

export interface InvitationResent {
  invitation: Invitation
  inviteLink?: string
}

export interface CreateInvitationsInput {
  emails: string[]
  role: InviteRole
  message?: string
  sendEmail: boolean
}

/** What the holder of an invitation link may see. */
export interface InvitationPreview {
  status: InvitationStatus
  organizationName?: string
  organizationDescription?: string
  organizationLogoUrl?: string
  type: InvitationType
  role?: MembershipRole
  invitedBy?: string
  /** e.g. j***@example.com */
  invitedEmailHint: string
  expiresAt: string
}

export interface InvitationAcceptance {
  organizationId: string
  organizationName: string
  role: MembershipRole
}
