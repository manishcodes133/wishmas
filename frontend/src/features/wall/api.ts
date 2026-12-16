import { apiClient } from '@/services/apiClient'
import type {
  CreatePostInput,
  CursorPage,
  ModerationAction,
  ModerationItem,
  WallComment,
  WallFilter,
  WallInfo,
  WallPost,
  WallReportReason,
} from './types'

const base = (eventId: string) => `/api/v1/events/${eventId}/wall`

export async function getWall(eventId: string): Promise<WallInfo> {
  const { data } = await apiClient.get<WallInfo>(base(eventId))
  return data
}

export async function getFeed(eventId: string, filter: WallFilter, cursor: string | null): Promise<CursorPage<WallPost>> {
  const { data } = await apiClient.get<CursorPage<WallPost>>(`${base(eventId)}/posts`, {
    params: { filter, size: 15, ...(cursor ? { cursor } : {}) },
  })
  return data
}

export async function createPost(eventId: string, input: CreatePostInput): Promise<WallPost> {
  const post = {
    title: input.announcement ? input.title : undefined,
    body: input.body,
    anonymous: input.anonymous,
    announcement: input.announcement,
  }
  if (!input.image) {
    const { data } = await apiClient.post<WallPost>(`${base(eventId)}/posts`, post)
    return data
  }
  const form = new FormData()
  form.append('post', new Blob([JSON.stringify(post)], { type: 'application/json' }))
  form.append('image', input.image)
  // Photos can take a while on slow connections.
  const { data } = await apiClient.post<WallPost>(`${base(eventId)}/posts`, form, { timeout: 60_000 })
  return data
}

export async function updatePost(eventId: string, postId: string, input: { title?: string | null; body: string }): Promise<WallPost> {
  const { data } = await apiClient.put<WallPost>(`${base(eventId)}/posts/${postId}`, input)
  return data
}

export async function deletePost(eventId: string, postId: string): Promise<void> {
  await apiClient.delete(`${base(eventId)}/posts/${postId}`)
}

export async function setLiked(eventId: string, postId: string, liked: boolean): Promise<{ liked: boolean; likeCount: number }> {
  const url = `${base(eventId)}/posts/${postId}/like`
  const { data } = liked ? await apiClient.put(url) : await apiClient.delete(url)
  return data as { liked: boolean; likeCount: number }
}

export async function setPinned(eventId: string, postId: string, pinned: boolean): Promise<WallPost> {
  const url = `${base(eventId)}/posts/${postId}/pin`
  const { data } = pinned ? await apiClient.put<WallPost>(url) : await apiClient.delete<WallPost>(url)
  return data
}

export async function setArchived(eventId: string, postId: string, archived: boolean): Promise<WallPost> {
  const url = `${base(eventId)}/posts/${postId}/archive`
  const { data } = archived ? await apiClient.put<WallPost>(url) : await apiClient.delete<WallPost>(url)
  return data
}

export async function fetchPostImage(eventId: string, postId: string): Promise<Blob> {
  const { data } = await apiClient.get<Blob>(`${base(eventId)}/posts/${postId}/image`, { responseType: 'blob' })
  return data
}

export async function getComments(eventId: string, postId: string, cursor: string | null): Promise<CursorPage<WallComment>> {
  const { data } = await apiClient.get<CursorPage<WallComment>>(`${base(eventId)}/posts/${postId}/comments`, {
    params: { size: 20, ...(cursor ? { cursor } : {}) },
  })
  return data
}

export async function addComment(eventId: string, postId: string, input: { body: string; anonymous: boolean }): Promise<WallComment> {
  const { data } = await apiClient.post<WallComment>(`${base(eventId)}/posts/${postId}/comments`, input)
  return data
}

export async function deleteComment(eventId: string, commentId: string): Promise<void> {
  await apiClient.delete(`${base(eventId)}/comments/${commentId}`)
}

export async function report(
  eventId: string,
  target: { kind: 'POST' | 'COMMENT'; id: string },
  input: { reason: WallReportReason; details?: string },
): Promise<void> {
  const path = target.kind === 'POST' ? `posts/${target.id}` : `comments/${target.id}`
  await apiClient.post(`${base(eventId)}/${path}/report`, input)
}

export async function getModerationQueue(eventId: string): Promise<ModerationItem[]> {
  const { data } = await apiClient.get<ModerationItem[]>(`${base(eventId)}/moderation`)
  return data
}

export async function moderate(eventId: string, item: { kind: 'POST' | 'COMMENT'; id: string }, action: ModerationAction): Promise<void> {
  const path = item.kind === 'POST' ? `posts/${item.id}` : `comments/${item.id}`
  await apiClient.post(`${base(eventId)}/moderation/${path}`, { action })
}
