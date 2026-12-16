import type { PlatformRole } from '@/features/auth/types'

export interface AdminOverview {
  organizations: number
  suspendedOrganizations: number
  users: number
  suspendedUsers: number
  staff: number
  events: number
  activeEvents: number
  openReports: number
  newUsersLast7Days: number
  newEventsLast7Days: number
  failedEmailsLast24Hours: number
  viewerRole: PlatformRole
}

export type AdminUserStatus = 'ACTIVE' | 'SUSPENDED' | 'DISABLED'

export interface AdminUser {
  id: string
  email: string
  name: string
  role: PlatformRole
  status: AdminUserStatus
  emailVerified: boolean
  createdAt: string
  organizations: number
  suspendedAt?: string
  suspensionReason?: string
}

export interface AdminOrganization {
  id: string
  name: string
  slug: string
  type: string
  status: 'ACTIVE' | 'ARCHIVED' | 'SUSPENDED'
  ownerName?: string
  members: number
  events: number
  createdAt: string
  suspendedAt?: string
  suspensionReason?: string
}

export interface AdminEvent {
  id: string
  name: string
  organizationId: string
  organizationName: string
  status: string
  type: string
  participants: number
  createdAt: string
  revealScheduledAt?: string
}

// ---------------------------------------------------------------- moderation

export type ModerationSource = 'CHAT_MESSAGE' | 'WALL_POST' | 'WALL_COMMENT' | 'USER'
export type ModerationStatus = 'OPEN' | 'IN_REVIEW' | 'RESOLVED' | 'DISMISSED'
export type ModerationResolution = 'NO_ACTION' | 'CONTENT_HIDDEN' | 'USER_WARNED' | 'USER_SUSPENDED'
export type ModerationView = 'active' | 'closed' | 'all'

export interface ModPerson {
  userId: string
  name?: string
  status?: string
}

export interface ModRef {
  id: string
  name?: string
}

export interface QueueItem {
  source: ModerationSource
  reportId: string
  reason: string
  details?: string
  createdAt: string
  status: ModerationStatus
  resolution?: ModerationResolution
  assignedTo?: ModPerson
  reporter?: ModPerson
  subject?: ModPerson
  organization?: ModRef
  event?: ModRef
  organizerStatus?: string
  notes: number
  contentAvailable: boolean
  canHide: boolean
  authorHidden: boolean
}

export interface ModNote {
  id: string
  author?: ModPerson
  body: string
  createdAt: string
}

export interface ModHistoryEntry {
  action: string
  actor?: ModPerson
  occurredAt: string
  details: Record<string, unknown>
}

export interface CaseView {
  item: QueueItem
  notes: ModNote[]
  history: ModHistoryEntry[]
  viewerIsAdmin: boolean
}

export interface ReportedContent {
  title?: string
  body?: string
  createdAt?: string
  hidden: boolean
}

// ---------------------------------------------------------------- analytics and audit

export interface DayPoint {
  day: string
  newUsers: number
  registrations: number
  newEvents: number
  newOrganizations: number
  chatMessages: number
  wallPosts: number
  cardsSent: number
}

export interface PlatformAnalytics {
  organizations: number
  users: number
  events: number
  activeEvents: number
  eventsByStatus: Record<string, number>
  days: number
  trend: DayPoint[]
}

export interface AuditEntry {
  id: string
  occurredAt: string
  scope: 'PLATFORM' | 'ORGANIZATION' | 'SYSTEM'
  action: string
  actorUserId?: string
  actorName?: string
  targetType?: string
  targetId?: string
  organizationId?: string
  organizationName?: string
  eventId?: string
  details: Record<string, unknown>
}

export interface AuditFilter {
  action?: string
  scope?: string
  actorId?: string
  organizationId?: string
  targetId?: string
  page: number
}
