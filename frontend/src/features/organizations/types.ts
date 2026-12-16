/** Shapes returned by the organization APIs. Keep in sync with the backend DTO records. */

export type OrganizationType = 'COMPANY' | 'PRIVATE_GROUP' | 'COMMUNITY'
export type OrganizationVisibility = 'PRIVATE' | 'PUBLIC'
export type OrganizationStatus = 'ACTIVE' | 'SUSPENDED' | 'ARCHIVED'
export type MembershipRole = 'OWNER' | 'ADMIN' | 'MEMBER'
export type MembershipStatus = 'ACTIVE' | 'SUSPENDED' | 'LEFT'

/**
 * What the caller may do, computed by the server. The UI only uses it to decide which controls to
 * show; the server re-checks every action.
 */
export interface Permissions {
  canUpdateDetails: boolean
  canChangeTypeAndVisibility: boolean
  canViewMembers: boolean
  canManageMembers: boolean
  canChangeRoles: boolean
  canArchive: boolean
  canLeave: boolean
}

export interface Organization {
  id: string
  name: string
  slug: string
  description?: string
  type: OrganizationType
  logoUrl?: string
  /** Members only. */
  contactEmail?: string
  websiteUrl?: string
  visibility: OrganizationVisibility
  status: OrganizationStatus
  /** Members only. */
  ownerId?: string
  memberCount: number
  /** Absent when the caller is not a member (public organizations). */
  currentUserRole?: MembershipRole
  currentUserMembershipStatus?: MembershipStatus
  permissions: Permissions
  createdAt: string
  updatedAt: string
}

export interface OrganizationSummary {
  id: string
  name: string
  slug: string
  type: OrganizationType
  logoUrl?: string
  status: OrganizationStatus
  role: MembershipRole
  membershipStatus: MembershipStatus
  memberCount: number
  joinedAt: string
  createdAt: string
}

/** A member as other members see them: no e-mail, phone or legal name. */
export interface Member {
  membershipId: string
  userId: string
  displayName: string
  hasAvatar: boolean
  role: MembershipRole
  status: MembershipStatus
  joinedAt: string
  isCurrentUser: boolean
}

export interface OrganizationInput {
  name: string
  type: OrganizationType
  description: string
  logoUrl: string
  contactEmail: string
  websiteUrl: string
  visibility: OrganizationVisibility
}
