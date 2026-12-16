export type PostType = 'TEXT' | 'IMAGE' | 'ANNOUNCEMENT'
export type WallFilter = 'ALL' | 'ANNOUNCEMENTS' | 'ARCHIVED'
export type WallReportReason = 'HARASSMENT' | 'INAPPROPRIATE' | 'SPAM' | 'IDENTITY' | 'OTHER'
export type ModerationAction = 'HIDE' | 'RESTORE' | 'DISMISS' | 'DELETE'

/** Null on anonymous content: the API never says who wrote it. */
export interface WallAuthor {
  userId: string
  displayName: string
  hasAvatar: boolean
}

export interface WallPost {
  id: string
  type: PostType
  title: string | null
  body: string
  anonymous: boolean
  author: WallAuthor | null
  image: { width: number; height: number } | null
  pinned: boolean
  archived: boolean
  likeCount: number
  likedByMe: boolean
  commentCount: number
  createdAt: string
  editedAt: string | null
  mine: boolean
  canEdit: boolean
  canDelete: boolean
  canManage: boolean
}

export interface WallComment {
  id: string
  postId: string
  body: string
  anonymous: boolean
  author: WallAuthor | null
  createdAt: string
  mine: boolean
  canDelete: boolean
}

export interface CursorPage<T> {
  items: T[]
  nextCursor: string | null
}

export interface WallInfo {
  enabled: boolean
  canPost: boolean
  canPostAnonymously: boolean
  canAnnounce: boolean
  canModerate: boolean
  readOnlyReason: string | null
  openReports: number
  pinned: WallPost[]
  latestAnnouncement: WallPost | null
}

export interface CreatePostInput {
  title?: string
  body: string
  anonymous: boolean
  announcement: boolean
  image?: File | null
}

export interface ModerationItem {
  kind: 'POST' | 'COMMENT'
  id: string
  postId: string
  postType: PostType | null
  title: string | null
  body: string
  hasImage: boolean
  hidden: boolean
  anonymous: boolean
  authorName: string | null
  openReports: number
  reasons: { reason: WallReportReason; count: number }[]
  details: string[]
  createdAt: string
  lastReportedAt: string | null
}
