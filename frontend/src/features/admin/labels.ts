import type { BadgeTone } from '@/components/ui/Badge'
import type { PlatformRole } from '@/features/auth/types'
import type { ModerationResolution, ModerationSource, ModerationStatus } from './types'

export const roleLabels: Record<PlatformRole, string> = {
  USER: 'User',
  PLATFORM_MODERATOR: 'Platform moderator',
  PLATFORM_ADMIN: 'Platform admin',
}

export const accountStatusTone: Record<string, BadgeTone> = { ACTIVE: 'success', SUSPENDED: 'danger', DISABLED: 'neutral', ARCHIVED: 'neutral' }

export const sourceLabels: Record<ModerationSource, string> = {
  CHAT_MESSAGE: 'Chat message',
  WALL_POST: 'Wall post',
  WALL_COMMENT: 'Wall comment',
  USER: 'User',
}

export const moderationStatusLabels: Record<ModerationStatus, string> = {
  OPEN: 'Open',
  IN_REVIEW: 'In review',
  RESOLVED: 'Resolved',
  DISMISSED: 'Dismissed',
}

export const moderationStatusTone: Record<ModerationStatus, BadgeTone> = {
  OPEN: 'warning',
  IN_REVIEW: 'info',
  RESOLVED: 'success',
  DISMISSED: 'neutral',
}

export const resolutionLabels: Record<ModerationResolution, string> = {
  NO_ACTION: 'No action needed',
  CONTENT_HIDDEN: 'Content hidden',
  USER_WARNED: 'User warned',
  USER_SUSPENDED: 'User suspended',
}

/** `EVENT_CANCELLED_BY_PLATFORM` → "Event cancelled by platform". */
export function humanize(code: string): string {
  const text = code.toLowerCase().replaceAll('_', ' ')
  return text.charAt(0).toUpperCase() + text.slice(1)
}

export const dateTime = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' })
export const dateOnly = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' })
