import type { WallAuthor, WallReportReason } from './types'

export function authorName(author: WallAuthor | null): string {
  return author ? author.displayName : 'Anonymous'
}

export const reportReasons: { value: WallReportReason; label: string }[] = [
  { value: 'HARASSMENT', label: 'Harassment or bullying' },
  { value: 'INAPPROPRIATE', label: 'Inappropriate content' },
  { value: 'SPAM', label: 'Spam' },
  { value: 'IDENTITY', label: 'Reveals someone’s Secret Santa or identity' },
  { value: 'OTHER', label: 'Something else' },
]

export const reasonLabel = (reason: WallReportReason) => reportReasons.find((r) => r.value === reason)?.label ?? reason

export const MAX_POST_LENGTH = 2000
export const MAX_COMMENT_LENGTH = 1000
export const MAX_TITLE_LENGTH = 120
export const MAX_IMAGE_BYTES = 5 * 1024 * 1024
