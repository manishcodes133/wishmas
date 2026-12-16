import type { BadgeTone } from '@/components/ui/Badge'
import type { DeliveryStatus, InvitationStatus, InvitationStatusFilter } from './types'

export const invitationStatusLabels: Record<InvitationStatus, string> = {
  PENDING: 'Pending',
  ACCEPTED: 'Accepted',
  DECLINED: 'Declined',
  EXPIRED: 'Expired',
  REVOKED: 'Revoked',
}

export const invitationStatusTones: Record<InvitationStatus, BadgeTone> = {
  PENDING: 'info',
  ACCEPTED: 'success',
  DECLINED: 'neutral',
  EXPIRED: 'warning',
  REVOKED: 'danger',
}

export const statusFilterOptions: { value: InvitationStatusFilter; label: string }[] = [
  { value: 'ALL', label: 'All statuses' },
  { value: 'PENDING', label: 'Pending' },
  { value: 'ACCEPTED', label: 'Accepted' },
  { value: 'DECLINED', label: 'Declined' },
  { value: 'EXPIRED', label: 'Expired' },
  { value: 'REVOKED', label: 'Revoked' },
]

export const deliveryLabels: Record<DeliveryStatus, string> = {
  NOT_SENT: 'Link only',
  QUEUED: 'Sending…',
  SENT: 'Email sent',
  FAILED: 'Email failed',
}
