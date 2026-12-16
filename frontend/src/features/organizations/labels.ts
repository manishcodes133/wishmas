import { Building2, HeartHandshake, Users, type LucideIcon } from 'lucide-react'
import type { BadgeTone } from '@/components/ui/Badge'
import type { MembershipRole, MembershipStatus, OrganizationStatus, OrganizationType, OrganizationVisibility } from './types'

export const typeLabels: Record<OrganizationType, string> = {
  COMPANY: 'Company',
  PRIVATE_GROUP: 'Private group',
  COMMUNITY: 'Community',
}

export const typeDescriptions: Record<OrganizationType, string> = {
  COMPANY: 'A workspace for the people of a company or team.',
  PRIVATE_GROUP: 'Friends or family exchanging gifts, kept private.',
  COMMUNITY: 'A club, school or neighbourhood.',
}

export const typeIcons: Record<OrganizationType, LucideIcon> = {
  COMPANY: Building2,
  PRIVATE_GROUP: HeartHandshake,
  COMMUNITY: Users,
}

export const visibilityLabels: Record<OrganizationVisibility, string> = {
  PRIVATE: 'Private',
  PUBLIC: 'Public',
}

export const visibilityDescriptions: Record<OrganizationVisibility, string> = {
  PRIVATE: 'Only members can see it exists.',
  PUBLIC: 'Anyone signed in can see its name and description, never its members.',
}

export const roleLabels: Record<MembershipRole, string> = { OWNER: 'Owner', ADMIN: 'Admin', MEMBER: 'Member' }
export const roleTones: Record<MembershipRole, BadgeTone> = { OWNER: 'gold', ADMIN: 'primary', MEMBER: 'neutral' }

export const membershipStatusLabels: Record<MembershipStatus, string> = { ACTIVE: 'Active', SUSPENDED: 'Suspended', LEFT: 'Left' }
export const membershipStatusTones: Record<MembershipStatus, BadgeTone> = { ACTIVE: 'success', SUSPENDED: 'warning', LEFT: 'neutral' }

export const organizationStatusLabels: Record<OrganizationStatus, string> = {
  ACTIVE: 'Active',
  SUSPENDED: 'Suspended',
  ARCHIVED: 'Archived',
}
export const organizationStatusTones: Record<OrganizationStatus, BadgeTone> = { ACTIVE: 'success', SUSPENDED: 'danger', ARCHIVED: 'warning' }

export const typeOptions = (Object.keys(typeLabels) as OrganizationType[]).map((value) => ({ value, label: typeLabels[value] }))
export const visibilityOptions = (Object.keys(visibilityLabels) as OrganizationVisibility[]).map((value) => ({
  value,
  label: visibilityLabels[value],
}))
