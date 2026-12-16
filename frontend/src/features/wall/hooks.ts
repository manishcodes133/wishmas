import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useMemo } from 'react'
import * as api from './api'
import type { CreatePostInput, ModerationAction, WallFilter, WallReportReason } from './types'

export const wallKeys = {
  all: (eventId: string) => ['wall', eventId] as const,
  info: (eventId: string) => ['wall', eventId, 'info'] as const,
  feed: (eventId: string, filter: WallFilter) => ['wall', eventId, 'feed', filter] as const,
  comments: (eventId: string, postId: string) => ['wall', eventId, 'comments', postId] as const,
  moderation: (eventId: string) => ['wall', eventId, 'moderation'] as const,
}

export function useWall(eventId: string, enabled = true) {
  return useQuery({ queryKey: wallKeys.info(eventId), queryFn: () => api.getWall(eventId), enabled, retry: false })
}

export function useFeed(eventId: string, filter: WallFilter, enabled = true) {
  return useInfiniteQuery({
    queryKey: wallKeys.feed(eventId, filter),
    queryFn: ({ pageParam }) => api.getFeed(eventId, filter, pageParam),
    initialPageParam: null as string | null,
    getNextPageParam: (last) => last.nextCursor,
    enabled,
    retry: false,
  })
}

/** Anything that changes posts refreshes the whole wall (info, feeds, moderation) for this event. */
function useWallMutation<TVars, TData>(eventId: string, fn: (vars: TVars) => Promise<TData>) {
  const client = useQueryClient()
  return useMutation({ mutationFn: fn, onSuccess: () => client.invalidateQueries({ queryKey: wallKeys.all(eventId) }) })
}

export function useCreatePost(eventId: string) {
  return useWallMutation(eventId, (input: CreatePostInput) => api.createPost(eventId, input))
}

export function useUpdatePost(eventId: string) {
  return useWallMutation(eventId, (v: { postId: string; title?: string | null; body: string }) =>
    api.updatePost(eventId, v.postId, { title: v.title, body: v.body }),
  )
}

export function useDeletePost(eventId: string) {
  return useWallMutation(eventId, (postId: string) => api.deletePost(eventId, postId))
}

export function useLike(eventId: string) {
  return useWallMutation(eventId, (v: { postId: string; liked: boolean }) => api.setLiked(eventId, v.postId, v.liked))
}

export function usePin(eventId: string) {
  return useWallMutation(eventId, (v: { postId: string; pinned: boolean }) => api.setPinned(eventId, v.postId, v.pinned))
}

export function useArchive(eventId: string) {
  return useWallMutation(eventId, (v: { postId: string; archived: boolean }) => api.setArchived(eventId, v.postId, v.archived))
}

export function useComments(eventId: string, postId: string, enabled: boolean) {
  return useInfiniteQuery({
    queryKey: wallKeys.comments(eventId, postId),
    queryFn: ({ pageParam }) => api.getComments(eventId, postId, pageParam),
    initialPageParam: null as string | null,
    getNextPageParam: (last) => last.nextCursor,
    enabled,
    retry: false,
  })
}

export function useAddComment(eventId: string, postId: string) {
  return useWallMutation(eventId, (v: { body: string; anonymous: boolean }) => api.addComment(eventId, postId, v))
}

export function useDeleteComment(eventId: string) {
  return useWallMutation(eventId, (commentId: string) => api.deleteComment(eventId, commentId))
}

export function useReport(eventId: string) {
  return useWallMutation(eventId, (v: { target: { kind: 'POST' | 'COMMENT'; id: string }; reason: WallReportReason; details?: string }) =>
    api.report(eventId, v.target, { reason: v.reason, details: v.details }),
  )
}

export function useModerationQueue(eventId: string, enabled: boolean) {
  return useQuery({ queryKey: wallKeys.moderation(eventId), queryFn: () => api.getModerationQueue(eventId), enabled, retry: false })
}

export function useModerate(eventId: string) {
  return useWallMutation(eventId, (v: { item: { kind: 'POST' | 'COMMENT'; id: string }; action: ModerationAction }) =>
    api.moderate(eventId, v.item, v.action),
  )
}

/** Object URL for a post's photo (fetched with the access token), revoked when no longer used. */
export function usePostImage(eventId: string, postId: string, enabled: boolean): { src: string | null; isError: boolean } {
  const { data: blob, isError } = useQuery({
    // Outside the ['wall', eventId] prefix: photos never change, so wall refreshes don't refetch them.
    queryKey: ['wall-image', eventId, postId],
    queryFn: () => api.fetchPostImage(eventId, postId),
    enabled,
    staleTime: 10 * 60_000,
    gcTime: 5 * 60_000,
    retry: false,
  })
  const src = useMemo(() => (enabled && blob ? URL.createObjectURL(blob) : null), [enabled, blob])
  useEffect(() => {
    if (!src) return
    return () => URL.revokeObjectURL(src)
  }, [src])
  return { src, isError }
}
