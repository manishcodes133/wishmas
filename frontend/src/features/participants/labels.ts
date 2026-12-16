import type { SelectOption } from '@/components/forms/SelectField'
import type { BadgeTone } from '@/components/ui/Badge'
import type { ParticipantSource, ParticipantStatus } from './types'

export const participantStatusLabels: Record<ParticipantStatus, string> = {
  PENDING_APPROVAL: 'Waiting for approval',
  APPROVED: 'Taking part',
  REJECTED: 'Declined',
  WITHDRAWN: 'Withdrew',
  REMOVED: 'Removed',
}

export const participantStatusTones: Record<ParticipantStatus, BadgeTone> = {
  PENDING_APPROVAL: 'warning',
  APPROVED: 'success',
  REJECTED: 'danger',
  WITHDRAWN: 'neutral',
  REMOVED: 'danger',
}

export const sourceLabels: Record<ParticipantSource, string> = {
  SELF: 'Signed up',
  LINK: 'Join link',
  ORGANIZER: 'Added by an organizer',
}

export const participantFilterOptions: SelectOption[] = [
  { value: 'ALL', label: 'All registrations' },
  ...(Object.keys(participantStatusLabels) as ParticipantStatus[]).map((value) => ({ value, label: participantStatusLabels[value] })),
]
