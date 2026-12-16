import { useQuery } from '@tanstack/react-query'
import { useEffect, useMemo } from 'react'
import { fetchAvatarBlob } from '@/features/auth/api'
import type { UserProfile } from '@/features/auth/types'

/**
 * Object URL for the signed-in user's profile picture, or null when they have none.
 *
 * The picture endpoint requires the bearer token, which an <img src> cannot send, so the bytes are
 * fetched through the API client and shown from a blob URL. `avatarVersion` is part of the query
 * key, so a new upload replaces the old picture everywhere at once.
 */
export function useAvatarUrl(user: Pick<UserProfile, 'id' | 'hasAvatar' | 'avatarVersion'> | null): string | null {
  const enabled = !!user?.hasAvatar
  const { data: blob } = useQuery({
    queryKey: ['avatar', user?.id, user?.avatarVersion],
    queryFn: fetchAvatarBlob,
    enabled,
    staleTime: Infinity,
    gcTime: 5 * 60_000,
    retry: false,
  })

  const href = useMemo(() => (enabled && blob ? URL.createObjectURL(blob) : null), [enabled, blob])
  useEffect(() => {
    if (!href) return
    return () => URL.revokeObjectURL(href)
  }, [href])

  return href
}
